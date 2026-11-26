package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.Optional;

/**
 * Ce qu'on affirme d'un service planifié (critères 7.1 à 7.3, ADR-0043) : son statut, le service
 * effectivement rendu (référentiel « service-offert » de l'organisation, celui du planifié par défaut),
 * la réalisation s'il a eu lieu, et la justification s'il n'a pas été entièrement réalisé.
 *
 * <p>Un service rendu, même en partie, porte sa réalisation; un service qui n'a pas eu lieu n'en porte
 * aucune — ni période, ni durée, ni tâche à lui imputer. Un service entièrement réalisé n'a rien à
 * justifier. Qu'une justification soit <em>exigée</em> pour les autres natures est la règle de
 * l'établissement ({@link RegleDeJustification}).
 */
public record ConstatDuService(Statut statut, IdentifiantValeur service, Optional<Realisation> realisation,
                               Optional<Justification> justification) {

    public ConstatDuService {
        if (statut == null) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.dites-advenu-service-choisissez-son-statut",
                    "Dites ce qu'il est advenu du service : choisissez son statut.");
        }
        if (service == null) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.service-rendu-nomme-service",
                    "Un service rendu nomme le service.");
        }
        realisation = realisation == null ? Optional.empty() : realisation;
        justification = justification == null ? Optional.empty() : justification;
        NatureDeRealisation nature = statut.nature();
        if (nature.aEteRendu() && realisation.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.service-realise-meme-partie-dit-quand-combien",
                    "Un service réalisé, même en partie, dit quand, combien de temps et où.");
        }
        if (!nature.aEteRendu() && realisation.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.service-eu-lieu-porte-ni-periode-ni-duree-ni",
                    "Un service qui n'a pas eu lieu ne porte ni période, ni durée, ni tâche.");
        }
        if (nature.estEntierementRealise() && justification.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.service-entierement-realise-rien-justifier",
                    "Un service entièrement réalisé n'a rien à justifier.");
        }
    }

    public NatureDeRealisation nature() {
        return statut.nature();
    }

    /** On confirme ce qui a eu lieu, jamais ce qui reste à venir. */
    public void exigerAccompliAvant(Instant maintenant) {
        if (realisation.filter(rendu -> rendu.periode().fin().isAfter(maintenant)).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.service-confirme-fois-rendu-sa-fin-encore-venir",
                    "Un service se confirme une fois rendu : sa fin est encore à venir.");
        }
    }
}
