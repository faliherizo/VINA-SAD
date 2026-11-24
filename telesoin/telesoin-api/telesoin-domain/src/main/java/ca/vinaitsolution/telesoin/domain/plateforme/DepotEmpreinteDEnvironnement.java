package ca.vinaitsolution.telesoin.domain.plateforme;

import java.util.Optional;

/** Devis 16.12 (ADR-0086) — l'empreinte d'environnement de la base (Liquibase 126). */
public interface DepotEmpreinteDEnvironnement {

    /**
     * L'empreinte de la base, ou rien si elle attend encore la sienne (base neuve, ou déjà déployée avant la
     * migration 126).
     *
     * @throws EmpreinteDisparue si la base n'en porte plus, pas même en attente
     */
    Optional<EmpreinteDEnvironnement> lire();

    /**
     * Estampille une base qui attend son empreinte, et rend celle qui est en vigueur : la proposée, ou celle qu'une
     * autre instance, démarrée au même moment, a inscrite la première. Une empreinte inscrite n'est jamais réécrite.
     */
    EmpreinteDEnvironnement estampiller(EmpreinteDEnvironnement proposee);
}
