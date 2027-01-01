-- V3 — Verrou optimiste sur l'en-tête de commande.
-- Deux envois simultanés ne doivent pas tous les deux réussir : le second
-- écraserait sent_at. Hibernate incrémente version à chaque écriture.

ALTER TABLE supplier_order
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
