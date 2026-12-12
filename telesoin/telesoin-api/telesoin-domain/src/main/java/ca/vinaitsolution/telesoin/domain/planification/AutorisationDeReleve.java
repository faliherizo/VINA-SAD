package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Ce qui autorise un relevé des horaires (critère 17.6; ADR-0231) : l'établissement a accordé à ce système de
 * l'organisme, enregistré comme client de l'API externe, le droit de relever ses horaires. Aucun rôle ne l'emporte —
 * ni le rôle partenaire du compte de service, ni aucun autre : seul l'octroi explicite à un client nommé ouvre le
 * relevé, et l'exiger en paramètre rend impossible un relevé sans lui.
 *
 * @param etablissement l'établissement qui a accordé le relevé
 * @param client        l'identifiant du client chez l'émetteur de jetons
 */
public record AutorisationDeReleve(IdentifiantEtablissement etablissement, String client) {

    public AutorisationDeReleve {
        if (etablissement == null || client == null || client.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.planification.autorisation-releve-nommee",
                    "Une autorisation de relevé nomme son établissement et son client.");
        }
    }

    /** Refuse un relevé dont l'autorisation ne vient pas de l'établissement du contexte. */
    public void exigerPour(ContexteAutorisation contexte) {
        if (!etablissement.equals(contexte.etablissement())) {
            throw new AccesRefuse("refus.domaine.planification.releve-autre-etablissement",
                    "Ce relevé n'est pas accordé par votre établissement.");
        }
    }
}
