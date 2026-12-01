package ca.vinaitsolution.telesoin.domain.demande;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Port de lecture du répertoire des partenaires pour l'orientation d'une demande (critère 2.4, ADR-0047) :
 * ce que l'orientation doit savoir d'un partenaire, rien de plus. Le répertoire appartient au module des
 * partenaires; sans lui, aucun partenaire n'est connu.
 */
public interface PartenairesDestinataires {

    /** Le partenaire de l'établissement du contexte, s'il est au répertoire. */
    Optional<PartenaireDestinataire> partenaire(ContexteAutorisation contexte, UUID partenaire);

    /**
     * Un partenaire, vu de l'orientation.
     *
     * @param recoitDesOrientations vrai s'il est actif et que son type ouvre le portail
     * @param servicesCouverts      les services qu'une entente en vigueur aujourd'hui couvre
     */
    record PartenaireDestinataire(UUID identifiant, String nom, boolean recoitDesOrientations,
                                  Set<IdentifiantValeur> servicesCouverts) {

        public PartenaireDestinataire {
            servicesCouverts = servicesCouverts == null ? Set.of() : Set.copyOf(servicesCouverts);
        }

        /** On n'oriente vers un partenaire que s'il en reçoit, pour un service qu'une entente couvre. */
        public void exigerPour(IdentifiantValeur service) {
            if (!recoitDesOrientations) {
                throw new RegleMetierViolee("refus.domaine.demande.recoit-orientation-suspendu-type-ouvre-portail",
                        "« {{nom}} » ne reçoit pas d'orientation : il est suspendu, ou son type n'ouvre pas le portail.",
                        ParametreDeRefus.texte("nom", String.valueOf(nom)));
            }
            if (!servicesCouverts.contains(service)) {
                throw new RegleMetierViolee("refus.domaine.demande.aucune-entente-vigueur-avec-couvre-service-demande",
                        "Aucune entente en vigueur avec « {{nom}} » ne couvre le service demandé.",
                        ParametreDeRefus.texte("nom", String.valueOf(nom)));
            }
        }
    }
}
