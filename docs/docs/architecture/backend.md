---
sidebar_position: 2
title: Architecture du backend
description: Organisation du code de l'API, conventions de chaque couche, frontière entre service et couche web, contrat OpenAPI et modèles de test.
---

# Architecture du backend

L'API Spring Boot est le backend unique de la suite RestoForge : StockForge et
SupplyForge consomment le même contrat. Cette page décrit l'état actuel du code
et la raison de chaque convention. Elle se met à jour dans la merge request qui
change une convention.

Le schéma de la base est décrit dans le
[modèle de données](./modele-de-donnees.md), les règles fonctionnelles dans les
[règles métier](../reference/regles-metier.md).

## Le trajet d'une requête

```mermaid
flowchart LR
    CLIENT["Client HTTP"] -->|"GET /products/1"| CTRL["ProductController"]
    subgraph TX["Transaction en lecture seule"]
        SRV["ProductService"] --> REPO["ProductRepository"]
    end
    CTRL --> SRV
    REPO --> DB[("PostgreSQL")]
    SRV -->|"Product (entité)"| CTRL
    CTRL -->|"ProductResponse (JSON)"| CLIENT
    SRV -.->|"ProductNotFoundException"| GEH["GlobalExceptionHandler"]
    GEH -.->|"404 ProblemDetail"| CLIENT
```

Le controller reçoit la requête et délègue au service. Le service ouvre la
transaction, interroge le repository et rend une entité. La transaction se
ferme en sortant du service : c'est **après** sa fermeture que le controller
convertit l'entité en DTO de réponse. Une exception métier remonte jusqu'à
`GlobalExceptionHandler`, qui la traduit en réponse HTTP.

## Organisation par domaine

Le code est découpé **par domaine métier**, jamais par couche technique.

```
com.restoforge.api
├── stock/
│   ├── product/      Product, ProductRepository, ProductService,
│   │                 ProductController, ProductNotFoundException,
│   │                 ProductNotFoundInRequestException
│   ├── supplier/     Supplier, SupplierRepository, SupplierService,
│   │                 SupplierController, SupplierNotFoundException
│   └── dto/          ProductResponse, ProductUpsertRequest, SupplierResponse…
├── commandes/        SupplierOrder, SupplierOrderLine, SupplierOrderStatus,
│                     SupplierOrderRepository, SupplierOrderService,
│                     SupplierOrderController, SupplierOrderNotFoundException,
│                     DuplicateProductInSupplierOrderException,
│                     ProductNotFromSupplierException,
│                     InvalidSupplierOrderStatusException,
│                     InvalidSupplierOrderStatusTransitionException,
│                     EmptySupplierOrderException
│   └── dto/          SupplierOrderResponse, SupplierOrderSummaryResponse,
│                     SupplierOrderLineResponse, SupplierOrderCreateRequest,
│                     SupplierOrderLineCreateRequest,
│                     SupplierOrderStatusRequest
├── common/           GlobalExceptionHandler
└── ApiApplication.java
```

- Les packages portent le vocabulaire métier, en français (`stock`,
  `commandes`) ; les classes restent en anglais.
- L'entité ne porte aucun suffixe : elle est le concept (`Product`). Le suffixe
  désigne un rôle technique (`ProductRepository`, `ProductService`,
  `ProductResponse`).
- `common/` accueille ce qui est partagé par tous les domaines, comme le format
  des erreurs.
- Les tests suivent le même chemin de package que la classe testée.

**Pourquoi.** Ce qui change ensemble vit ensemble : une évolution du stock
touche un seul package. Le détail de la décision figure dans
l'[ADR-006](../adr/adr-006-decoupage-par-domaine.md).

## Entités JPA

Le schéma est créé par Flyway, jamais par Hibernate. Au démarrage,
`ddl-auto: validate` compare le mapping au schéma : un écart empêche
l'application de démarrer, et c'est le filet de sécurité principal.

| Convention | Pourquoi |
| --- | --- |
| `@GeneratedValue(strategy = IDENTITY)` | Les clés sont `BIGINT GENERATED ALWAYS AS IDENTITY` ; `AUTO` chercherait une séquence absente |
| `BigDecimal` pour les quantités et les prix, jamais `double` | Les colonnes sont `NUMERIC` ; un flottant binaire fausse les montants |
| Comparer avec `compareTo(...)`, jamais `equals()` | `2.0` et `2.00` ne sont pas égaux au sens de `equals` |
| `Long` et `BigDecimal`, jamais les types primitifs | Un id absent vaut `null`, pas `0` |
| `@ManyToOne(fetch = LAZY, optional = false)` | Le défaut est `EAGER`, qui charge la relation à chaque lecture |
| Un constructeur `protected` sans argument, plus un constructeur métier | Hibernate exige le premier ; le second est le seul à utiliser dans le code |
| Pas d'`equals` ni de `hashCode` | Un id encore `null` avant l'insertion les rend trompeurs |
| Annotations sur les champs, jamais sur les getters | Hibernate ignore alors les méthodes calculées comme `isBelowThreshold()` |
| Valeurs par défaut initialisées en Java (`= BigDecimal.ZERO`) | Hibernate écrit toutes les colonnes : un `DEFAULT` SQL ne s'applique pas |
| `@Version` sur `SupplierOrder` | Deux envois simultanés ne doivent pas tous les deux réussir ni écraser `sentAt` |
| Pas de Lombok | Le code reste explicite et lisible sans plugin |

Une règle qui ne dépend que de l'objet vit **sur l'entité** :
`Product.isBelowThreshold()` porte la [règle 14](../reference/regles-metier.md),
`Product.suggestedQuantity()` les [règles 2 et 6](../reference/regles-metier.md).
Le stock n'a pas de setter : il n'évolue que par `replaceStock`, appelée
lors d'une saisie d'inventaire (`PUT /products/{id}/stock`) ou, plus tard,
à la réception d'une commande (règle 8).

## Repositories

- Un repository reste vide tant qu'aucun appelant n'a besoin d'autre chose que
  le CRUD hérité de `JpaRepository` : pas de méthode « pour plus tard ».
- Le type de retour d'une méthode dérivée est un contrat : `Optional` si la
  colonne est unique en base, `List` sinon. `product.name` n'est pas unique.
- Une méthode héritée ne se surcharge jamais avec un type primitif
  (`findById(long)` à côté de `findById(Long)`) : deux méthodes homonymes, deux
  comportements, aucun avertissement.
- Une méthode dérivée compare un champ à un paramètre, jamais à un autre champ.
  « Produits sous le seuil » demande une requête JPQL (`@Query`).

`ProductRepository` redéclare `findAll()` et `findById()`, et déclare
`findAllBelowThreshold()`, `findBySupplierId()` et
`findBySupplierIdBelowThreshold()`, pour charger le fournisseur : voir
[la frontière service / web](#charger-explicitement-les-relations-lues-par-un-dto).

Certaines méthodes interrogent les tables de commandes via du SQL natif
(`existsOrderLineForProduct`, `existsOrderForSupplier`) : la suppression
catalogue vérifie qu'aucune ligne ou commande ne référence l'entité
(règles 16 et 17). Elles restent natives parce que `commandes` dépend de
`stock` ; si `stock` se mettait à dépendre de `commandes`, les deux domaines
seraient liés dans les deux sens.

## Services

- Le service renvoie des **entités**. La conversion en DTO se fait dans le
  controller, car d'autres services l'appellent : le service des commandes
  lira le prix d'un produit pour le recopier sur une ligne (règle 10).
- Ses méthodes sont `public` : il est appelé depuis d'autres packages. En Java,
  l'absence de modificateur signifie package-private.
- `@Transactional(readOnly = true)` sur la classe ; chaque méthode d'écriture
  surcharge avec `@Transactional`.
- `getX` renvoie l'objet ou lève une exception métier
  (`XNotFoundException extends RuntimeException`) ; `findX` renvoie un
  `Optional`.
- Les exceptions métier ne portent aucun code HTTP ni import Spring Web : la
  couche web les traduit. Un id de ressource dans l'URL (ex. fournisseur sur
  `GET /suppliers/{id}`) lève `SupplierNotFoundException` → 404 ; un
  `supplierId` inconnu dans le corps d'un POST/PUT produit, ou dans
  `POST /supplier-orders`, lève `SupplierNotFoundInRequestException` → 422.
  Un `productId` inconnu dans le corps de `POST /supplier-orders` lève
  `ProductNotFoundInRequestException` → 422 ; un produit qui n'appartient pas
  au fournisseur de la commande lève `ProductNotFromSupplierException` → 422.
- Injection par constructeur, dans un champ `private final`, sans `@Autowired`.

## Controllers et DTO

- Le controller ne contient aucune logique : il appelle le service, convertit
  le résultat avec `XResponse.from(entité)` et le renvoie.
- Un DTO de réponse est un `record` Java, rangé dans le sous-package `dto/`.
  L'entité ne sort jamais du controller : le DTO protège le contrat d'API des
  évolutions du schéma.
- Les champs d'un DTO sont ceux dont un écran a besoin, pas le miroir de la
  table. Chaque champ est une promesse faite à deux applications.
- Une valeur calculée par une règle métier est exposée par l'API
  (`belowThreshold`, `suggestedQuantity`), pas recalculée par les applications.
- Le controller ne rattrape aucune exception : la traduction est centralisée.

## Frontière service / web

### Open Session In View désactivé

`spring.jpa.open-in-view` est à `false` dans `application.yml`.

Activé (le défaut de Spring Boot), ce réglage garde la session Hibernate ouverte
jusqu'à la fin de la requête HTTP. Le controller peut alors lire une relation
`LAZY` après la fin du service : chaque lecture déclenche une requête SQL
silencieuse, et la connexion à la base reste tenue pendant toute la requête.

Désactivé, toute lecture d'une relation non chargée hors du service lève une
`LazyInitializationException`. L'erreur apparaît dès le développement, au lieu
d'une lenteur découverte plus tard — la même logique que `ddl-auto: validate`.

### Charger explicitement les relations lues par un DTO

`ProductResponse` expose le nom du fournisseur. `ProductRepository` annote
donc `findAll()`, `findById()`, `findAllBelowThreshold()`, `findBySupplierId()`
et `findBySupplierIdBelowThreshold()` avec
`@EntityGraph(attributePaths = "supplier")`, qui charge le fournisseur dans la
même requête que le produit.

`SupplierOrderSummaryResponse` lit le nom du fournisseur, le nombre de lignes
et le total. `findAllByOrderByCreatedAtDescIdDesc` charge donc `supplier` et
`lines`. `SupplierOrderResponse` lit en plus le produit de chaque ligne :
`findById` charge aussi `lines.product`.

**Conséquence assumée.** Tout appelant de ces lectures de `ProductRepository`
reçoit le fournisseur, qu'il en ait besoin ou non. Un commentaire au-dessus des
méthodes le signale, puisque l'appel ne le montre pas. Si un appelant fréquent
n'a pas besoin du fournisseur, la réponse est une méthode au nom explicite
(`findAllWithSupplier()`), et `findAll()` retrouve son comportement standard.

### Erreurs au format ProblemDetail

`common/GlobalExceptionHandler` (`@RestControllerAdvice`) traduit les exceptions
métier en réponses au format `ProblemDetail` (RFC 9457). Spring le fournit
nativement et pose le type de contenu `application/problem+json`.

```json
{
  "type": "about:blank",
  "title": "Not Found",
  "status": 404,
  "detail": "Product not found with id: 999",
  "instance": "/products/999"
}
```

Une nouvelle exception métier s'accompagne d'une méthode `@ExceptionHandler`
dans cette classe, qui choisit son code HTTP. Toutes les erreurs de l'API ont
ainsi le même format, lu de la même façon par toutes les applications.

Un JSON illisible lève `HttpMessageNotReadableException`. Le handler répond
400 avec un `detail` fixe, `Malformed JSON request`, sans reprendre le
message de Jackson : celui-ci cite souvent un nom de classe Java.

Un conflit de `@Version` lève `OptimisticLockingFailureException`. Le handler
répond 409 avec un `detail` fixe, `Supplier order was modified concurrently`.

### Options écartées

| Option | Raison de l'écart |
| --- | --- |
| Laisser Open Session In View activé | Requêtes en trop invisibles (N+1), connexion tenue pendant toute la requête HTTP |
| Convertir en DTO dans le service | Le service servirait le contrat HTTP au lieu des autres services |
| `ResponseStatusException` dans chaque controller | Logique « introuvable » dupliquée et format d'erreur propre à chaque controller |
| Méthodes explicites (`findAllWithSupplier()`) dès maintenant | Plus lisibles à l'appel, mais un seul appelant existe ; à reconsidérer quand un appelant n'aura pas besoin du fournisseur |

## Modèles de test

Chaque couche a un modèle de test, à reprendre pour les classes suivantes.

| Couche | Exemple | Mise en place | Ce qu'il prouve |
| --- | --- | --- | --- |
| Repository | `ProductRepositoryTest` | `@DataJpaTest`, base conservée (`Replace.NONE`), PostgreSQL éphémère par Testcontainers | Le mapping et les requêtes, sur un vrai PostgreSQL |
| Service | `ProductServiceTest` | Mockito seul (`@ExtendWith(MockitoExtension.class)`), sans Spring ni Docker | La logique du service, pas la simple délégation |
| Service (intégration) | `SupplierOrderServiceIntegrationTest` | `@SpringBootTest`, Testcontainers, service réel, sans mock | Règle 12, atomicité de l'écriture, prix figé (règle 10) |
| Controller | `ProductControllerTest` | `@WebMvcTest(ProductController.class)`, service remplacé par `@MockitoBean`, `MockMvc` | Le code HTTP, le JSON et le format des erreurs |

**Repository.** Aucun profil n'est actif en test : la base est vide et chaque
test crée ses données, avec `TestEntityManager` pour les entités annexes.
Toujours appeler `flush()` puis `clear()` avant de relire : sinon Hibernate
rend l'objet de son cache sans interroger la base, et le test ne prouve rien.
Les montants se comparent avec `isEqualByComparingTo("8.40")`.

**Service.** On ne teste pas une méthode qui ne fait que déléguer.
`isSameAs` vérifie que le service rend l'objet du repository ;
`assertThatThrownBy(...)` vérifie l'exception et son message.

**Service (intégration).** Un mock ne prouve ni le rollback ni le prix figé
en base. `SupplierOrderServiceIntegrationTest` démarre le contexte complet
contre Testcontainers. La classe n'est pas `@Transactional` : la transaction
du test masquerait celle du service, et un refus de la deuxième ligne
pourrait laisser croire que rien n'a été écrit. Après le refus, le test
compte `supplier_order` et `supplier_order_line`. Chaque test nettoie ses
données en fin de méthode.

**Controller.** `@WebMvcTest` ne charge que la couche web : les controllers et
`GlobalExceptionHandler`. Avec Spring Boot 4, chaque tranche de test a son
starter : `@WebMvcTest` est fourni par `spring-boot-starter-webmvc-test`
(package `org.springframework.boot.webmvc.test.autoconfigure`), comme
`@DataJpaTest` par `spring-boot-starter-data-jpa-test`. `@MockitoBean`
remplace `@MockBean`, retiré.

## Contrat OpenAPI

La spec n'est pas un fichier du dépôt. `springdoc-openapi-starter-webmvc-ui`
(version explicite dans `api/pom.xml` : le parent Spring Boot ne la gère pas)
la construit au démarrage à partir des controllers, et l'API la sert
elle-même. Aucune classe de configuration n'est ajoutée.

### Où lire la spec

L'API démarrée, deux adresses :

| Lecture | Adresse |
| --- | --- |
| Spec JSON, le contrat | `http://localhost:8080/v3/api-docs` |
| Swagger UI, la même spec en page interactive | `http://localhost:8080/swagger-ui.html` |

Le JSON est la source lue par un générateur de types. Swagger UI ne fait que
l'afficher.

On ne versionne pas de fichier OpenAPI à côté du code : springdoc construit la
spec à partir des controllers présents au démarrage. Une route ajoutée ou
retirée se reflète à la lecture suivante de `/v3/api-docs`.

Les règles suivantes reprennent la numérotation du ticket OpenAPI (RES-11). Elles
n'ont **aucun lien** avec les numéros des
[règles métier](../reference/regles-metier.md).

### R1 — springdoc 3.x aligné sur Spring Boot 4.1

Dépendance `springdoc-openapi-starter-webmvc-ui`, version explicite dans
`api/pom.xml` (3.2.0) : le parent Spring Boot ne la gère pas. Chaque série de
springdoc suit une génération de Spring Boot (v2 pour Boot 3, v3 pour Boot 4).
Une version mal assortie fait échouer le démarrage ou renvoie une Swagger UI
en 404. À chaque montée de Spring Boot, vérifier la version de springdoc.

### R2 — Aucune annotation OpenAPI sur les controllers

Pendant le MVP, les controllers ne portent ni `@Operation`, ni `@Schema`, ni
autre annotation de la famille swagger. springdoc infère la spec depuis les
mappings Spring (`@GetMapping`, `@RequestMapping`), les types de retour et les
DTO. C'est volontaire : la spec reste la vérité du code sans couche de
commentaires à maintenir en parallèle. Quand l'authentification arrivera, on
pourra enrichir la doc au besoin ; en attendant, leur absence est une décision
documentée, pas un oubli.

### R3 — Spec et Swagger UI actifs dans tous les profils (MVP)

Aucune propriété `springdoc.api-docs.enabled` ni `springdoc.swagger-ui.enabled`
ne désactive l'exposition par profil : `/v3/api-docs` et `/swagger-ui.html`
restent joignables que l'API tourne avec le profil par défaut, `dev`, dans le
conteneur compose ou lors des tests qui chargent le contexte complet. C'est
assumé pour le MVP (développement et intégration des fronts sans friction).
L'arrivée de l'authentification imposera très probablement de restreindre
Swagger en production ; la règle actuelle fixe explicitement ce qui est en place
aujourd'hui.

### R4 — Test de garde sur le contexte complet

`@WebMvcTest` ne charge qu'une tranche de l'application : il ne voit pas la
configuration springdoc qui tourne vraiment. `OpenApiDocsTest`, dans le package
racine `com.restoforge.api` (la spec couvre tous les domaines, pas un seul),
démarre le contexte comme `ApiApplicationTests` : `@SpringBootTest` et l'import
de `TestcontainersConfiguration`, plus `@AutoConfigureMockMvc` pour obtenir un
`MockMvc`.

Le test appelle `GET /v3/api-docs`, attend 200, et vérifie que le JSON contient
le chemin `/products/{id}`. Sans la dépendance springdoc, cette adresse répond
404 : le test passe au rouge. Un test qui resterait vert ne protégerait rien.
