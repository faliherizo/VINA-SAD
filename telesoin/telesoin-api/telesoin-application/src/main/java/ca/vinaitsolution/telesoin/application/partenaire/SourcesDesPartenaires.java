package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite;
import ca.vinaitsolution.telesoin.domain.demande.DepotDemandes;
import ca.vinaitsolution.telesoin.domain.demande.DepotOrientations;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotMandats;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotReglesDesTypes;
import ca.vinaitsolution.telesoin.domain.partenaire.SecondsFacteursDesComptes;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Ce que lisent et écrivent les cas d'utilisation des partenaires (ADR-0047), regroupé pour garder des
 * signatures courtes. Le calendrier de l'établissement et la source des identifiants sont injectés pour que
 * les essais soient déterministes.
 *
 * @param ailleurs ce que le module lit des modules qu'il requiert, toujours par leurs ports
 * @param regles   les règles par type de prestataire et le second facteur des comptes (critère 8.3, ADR-0141)
 */
public record SourcesDesPartenaires(DepotPartenaires partenaires, DepotMandats mandats, Ailleurs ailleurs,
                                    ConsulterLesReferentiels referentiels, CalendrierDesEtablissements calendrier,
                                    Supplier<UUID> identifiants, ReglesParType regles) {

    /** Les versions des règles par type, et la lecture du second facteur que ces règles peuvent exiger. */
    public record ReglesParType(DepotReglesDesTypes versions, SecondsFacteursDesComptes secondsFacteurs) {
    }

    /**
     * Les modules requis : les demandes et leurs orientations (ADR-0029), le registre des usagers et leurs
     * consentements par finalité (ADR-0028), la structure (équipes, territoires) et les comptes.
     */
    public record Ailleurs(DepotDemandes demandes, DepotOrientations orientations, DepotUsagers usagers,
                           DepotOrganisation organisation, DepotComptes comptes,
                           ConsentementsParFinalite consentements) {
    }
}
