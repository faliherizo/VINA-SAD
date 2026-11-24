package ca.vinaitsolution.telesoin.domain.plateforme;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Devis 16.12 (ADR-0086) — l'empreinte d'environnement d'une base : sa nature et un identifiant unique, inscrits une
 * fois, au premier démarrage, ou par la procédure d'anonymisation qui ré-estampille une copie.
 *
 * <p>Une sauvegarde emporte l'empreinte avec les données : une base de production restaurée ailleurs reste marquée
 * production, et toute instance qui n'est pas de production refuse d'y démarrer.
 *
 * @param nature        nature de la base
 * @param identifiant   identifiant unique de la base, renouvelé à chaque ré-estampillage
 * @param estampilleeLe instant de l'estampillage
 * @param origine       ce qui l'a estampillée : le premier démarrage, ou la procédure et la personne qui l'a menée
 */
public record EmpreinteDEnvironnement(NatureDEnvironnement nature, UUID identifiant, Instant estampilleeLe,
                                      String origine) {

    public static final String PREMIER_DEMARRAGE = "premier démarrage";

    public EmpreinteDEnvironnement {
        Objects.requireNonNull(nature, "nature");
        Objects.requireNonNull(identifiant, "identifiant");
        Objects.requireNonNull(estampilleeLe, "estampilleeLe");
        Objects.requireNonNull(origine, "origine");
    }

    /** L'empreinte qu'une base reçoit au premier démarrage d'une instance : la nature que celle-ci déclare. */
    public static EmpreinteDEnvironnement auPremierDemarrage(NatureDEnvironnement declaree, UUID identifiant,
                                                             Instant maintenant) {
        return new EmpreinteDEnvironnement(declaree, identifiant, maintenant, PREMIER_DEMARRAGE);
    }

    /**
     * Admet une instance de la nature déclarée sur cette base, ou la refuse.
     *
     * <p>Seule la frontière de la production est gardée : une base de formation sous une instance de test ne contient
     * que des données fictives ou anonymisées, et ne fait courir aucun risque à des renseignements réels.
     *
     * @throws BaseDeProductionHorsDeLaProduction si la base est de production et l'instance ne l'est pas
     * @throws BaseHorsProductionEnProduction     si l'instance est de production et la base ne l'est pas
     */
    public void admettre(NatureDEnvironnement declaree) {
        if (nature.estProduction() == declaree.estProduction()) {
            return;
        }
        if (nature.estProduction()) {
            throw new BaseDeProductionHorsDeLaProduction(declaree, this);
        }
        throw new BaseHorsProductionEnProduction(this);
    }
}
