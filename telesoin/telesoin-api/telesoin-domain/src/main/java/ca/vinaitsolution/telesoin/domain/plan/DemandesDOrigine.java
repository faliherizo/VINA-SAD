package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Ce que les plans d'intervention lisent des demandes de services (critère 4.2 du Devis, ADR-0124) : la demande
 * d'où un plan découle, choisie parmi celles de l'usager, et de quoi la nommer.
 *
 * <p>Port propre aux plans, implanté dans le contexte « demandes » : aucun agrégat de demande ne circule hors de son
 * contexte, et les plans ne lisent pas ses tables. Une demande que la personne ne peut pas lire — permission absente,
 * équipe hors de sa portée, autre établissement — n'existe pas pour ce port.
 */
public interface DemandesDOrigine {

    /** Aucune demande lisible : le plan garde l'identifiant, sans libellé ni choix possible. */
    DemandesDOrigine AUCUNE = new DemandesDOrigine() {
        @Override
        public List<DemandeDOrigine> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return List.of();
        }

        @Override
        public Optional<DemandeDOrigine> lisible(ContexteAutorisation contexte, UUID demande) {
            return Optional.empty();
        }
    };

    /** Les demandes de cet usager que la personne peut lire, les plus récentes d'abord. */
    List<DemandeDOrigine> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager);

    /** Cette demande, si elle est dans l'établissement du contexte et que la personne peut la lire. */
    Optional<DemandeDOrigine> lisible(ContexteAutorisation contexte, UUID demande);

    /**
     * Une demande telle qu'un plan la nomme.
     *
     * @param libelle le service demandé et l'objet de la demande, abrégé
     * @param etat    le libellé de son état dans le cycle de vie de l'établissement
     */
    record DemandeDOrigine(UUID identifiant, IdentifiantUsager usager, String libelle, String etat, Instant recueA) {

        public DemandeDOrigine {
            Objects.requireNonNull(identifiant, "identifiant");
            Objects.requireNonNull(usager, "usager");
            Objects.requireNonNull(libelle, "libelle");
        }

        /** Vrai si la demande est celle de cet usager : un plan ne découle que d'une demande de son usager. */
        public boolean concerne(IdentifiantUsager autre) {
            return usager.equals(autre);
        }
    }
}
