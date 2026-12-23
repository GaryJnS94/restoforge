---
sidebar_position: 3
title: Du ticket au merge
description: Le cycle de travail de RestoForge — colonnes du board, format d'un ticket, branche, commits, merge request, relecture et merge — et la Definition of Done commune à tous les tickets.
---

# Du ticket au merge

Le suivi se fait dans Linear (équipe RES), le code dans GitLab. Les deux sont
reliés : une fois la merge request ouverte, le ticket avance tout seul.

```mermaid
flowchart LR
    T["Todo"] --> D["In Progress<br/>MR en draft"]
    D --> R["In Review<br/>MR sortie du draft"]
    R -->|"corrections"| R
    R --> M["Done<br/>MR mergée"]
```

## Les colonnes du board

| Colonne | Ce qu'elle veut dire | Ce qui y amène le ticket |
| --- | --- | --- |
| **Backlog** | Pas encore prêt à coder | Sa création |
| **Todo** | Prêt : règles et critères écrits, rien ne le bloque | À la main |
| **In Progress** | En cours de développement | L'ouverture de la MR en draft |
| **In Review** | En relecture | La sortie du draft |
| **Done** | Livré | Le merge |

On prend toujours le premier ticket de *Todo*, et un seul à la fois. Quand il
est terminé, le suivant passe de *Backlog* à *Todo*.

Une issue parent, qu'aucune MR ne porte, se ferme à la main une fois toutes ses
sous-issues terminées.

## Qui fait quoi

| Rôle | Tenu par | Ce qu'il fait |
| --- | --- | --- |
| Product Owner | Le développeur | Tranche les règles et l'ordre des tickets |
| Business Analyst | Un agent IA | Rédige les tickets, que le développeur valide |
| Scrum Master | Un agent IA | Fait le point sur le board, déplace un ticket sur demande |
| Développeur | Le développeur | Écrit tout le code et merge |
| Coach back, coach front | Des agents IA | Expliquent, proposent une approche, n'écrivent pas de code |
| Lead Dev | Un agent IA | Relit la MR ; il n'approuve pas et ne merge pas |

## 1. Le ticket

Le ticket dit **quoi** et **pourquoi**. Le **comment** se décide au moment de
coder, avec le coach si besoin.

| Rubrique | Contenu |
| --- | --- |
| **Besoin** | En tant que…, je veux…, pour… |
| **Contexte** | Ce qui existe déjà, en une ou deux phrases |
| **À faire** | Ce qui doit exister à la fin : une route, un écran, une page de doc |
| **Règles de gestion** | Les règles concernées, avec leur numéro (RG10) dans les [règles métier](../reference/regles-metier.md) |
| **Critères d'acceptation** | Des cases à cocher, avec de vraies valeurs : une situation, puis le résultat attendu |
| **Maquette** | L'écran Figma, s'il y en a un |
| **Hors périmètre** | Ce qu'on ne fait pas, et le ticket qui s'en charge |

- Un ticket décrit **un comportement vérifiable** et tient en une session de
  travail. On découpe par comportement visible (« consulter une commande »),
  pas par couche technique.
- Une règle qui n'existe pas encore est marquée **nouvelle** : le ticket
  l'ajoute aux règles métier, dans la même MR que le code.
- Un module ou un écran entier est une **Feature** : une issue parent, avec son
  découpage et ses questions à trancher. Ses sous-issues sont créées à son
  ouverture, pas avant.

## 2. La branche

Linear génère le nom de branche de chaque ticket (bouton « Copy git branch
name ») : `garyjohnson1994/res-XX-titre-du-ticket`.

```bash
git switch main && git pull
git switch -c garyjohnson1994/res-XX-titre-du-ticket
```

## 3. Les commits

Format : `[RES-XX] type(scope): description`.

| Élément | Valeurs |
| --- | --- |
| `type` | `feat`, `fix`, `test`, `refactor`, `docs`, `chore` — d'après l'apport principal : une MR qui livre du code, sa doc et ses tests reste `feat` |
| `scope` | Le domaine (`stock`, `commandes`, `common`) ou la brique (`web`, `mobile`, `forge-ui`, `docs`, `infra`) |

Un commit par étape franchie. Chaque fichier s'ajoute individuellement, puis on
contrôle ce qui part :

```bash
git add chemin/du/fichier
git diff --staged --stat   # uniquement les fichiers attendus
git commit -m "[RES-XX] feat(stock): description"
```

:::caution[Aucun fichier hors périmètre]

Deux cas déjà rencontrés : des classes vides créées par l'IDE « pour plus
tard », et un `package-lock.json` réécrit par `npm install`. Ni l'un ni l'autre
n'entre dans un commit. Dans `docs/`, on installe avec `npm ci`.

:::

## 4. La merge request

- **Ouverte en draft dès le premier push.** Tant qu'elle est en draft, GitLab
  refuse le merge.
- **Titre renommé** au format `[RES-XX] type(scope): description`. GitLab le
  génère depuis le nom de la branche, ce qui ne respecte pas la convention. Le
  titre devient la première ligne du commit final.
- **Description courte et factuelle** : ce que la MR apporte. Le modèle de
  squash de GitLab (`%{title}`, une ligne vide, `%{description}`) en fait le
  corps du commit final. Les critères d'acceptation restent dans Linear.

## 5. La relecture

1. Cocher les critères d'acceptation du ticket, un par un, en les vérifiant.
2. **Mark as ready** : la MR quitte le draft.
3. Demander la relecture au Lead Dev, avec le numéro de la MR et le texte du
   ticket.
4. Corriger ce qui est bloquant, sur la même branche. Une remarque refusée se
   justifie dans la MR.

## 6. Le merge

Le merge a lieu **quand la Definition of Done est atteinte**, pas avant : une
MR mergée clôt son ticket automatiquement.

1. Cocher **Squash commits** (décoché par défaut).
2. Cocher **Delete source branch**.
3. **Merge**.

### Definition of Done

La même pour tous les tickets, qui ne la recopient pas :

- tous les critères d'acceptation sont cochés ;
- `./mvnw test` est vert si l'API a changé, et Swagger UI montre la route ;
- `npm run build` passe dans `docs/` si la doc a changé ;
- la doc touchée par le ticket est à jour, dans la même MR ;
- les remarques bloquantes de la relecture sont traitées ;
- aucun fichier hors périmètre n'est modifié.

## Labels Linear

| Famille | Labels |
| --- | --- |
| Domaine | `back`, `front-web`, `mobile`, `design`, `forge-ui`, `infra`, `docs` |
| Module | `module:stock`, `module:commandes` |
| Type | `Feature`, `Bug`, `tech-debt`, `spike` |
| Périmètre | `hors-mvp` : une idée capturée, hors du projet Linear, qui ne se code pas pendant le MVP |

## Dépôts

GitLab est le dépôt principal (merge requests, CI). Un miroir GitHub,
`GaryJnS94/restoforge`, en reproduit les branches en lecture.
