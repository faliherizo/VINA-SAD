package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Optional;

/**
 * Ce que vise une cible (ADR-0175) : l'établissement entier, ou un programme-service, un service ou une priorité
 * désigné par sa valeur de référentiel.
 */
public record PorteeDeCible(NiveauDeRegroupement niveau, IdentifiantValeur valeur) {

    public static final PorteeDeCible ETABLISSEMENT = new PorteeDeCible(NiveauDeRegroupement.ETABLISSEMENT, null);

    public PorteeDeCible {
        if (niveau == null) {
            throw new RegleMetierViolee("refus.domaine.rapport.cible-precise-sa-portee",
                    "Une cible précise sa portée : l'établissement, un programme-service, un service ou une priorité.");
        }
        if ((niveau == NiveauDeRegroupement.ETABLISSEMENT) != (valeur == null)) {
            throw new RegleMetierViolee("refus.domaine.rapport.portee-de-cible-nomme-sa-valeur",
                    "Une cible d'un programme-service, d'un service ou d'une priorité nomme sa valeur; "
                            + "celle de l'établissement n'en nomme aucune.");
        }
    }

    public Optional<IdentifiantValeur> valeurEventuelle() {
        return Optional.ofNullable(valeur);
    }
}
