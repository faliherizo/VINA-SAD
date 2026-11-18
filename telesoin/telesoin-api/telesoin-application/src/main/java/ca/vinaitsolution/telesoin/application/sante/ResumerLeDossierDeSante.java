package ca.vinaitsolution.telesoin.application.sante;

import java.util.function.Function;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.sante.AllergieOuIntolerance;
import ca.vinaitsolution.telesoin.domain.sante.DepotAllergies;
import ca.vinaitsolution.telesoin.domain.sante.DepotMedication;
import ca.vinaitsolution.telesoin.domain.sante.DepotProblemes;
import ca.vinaitsolution.telesoin.domain.sante.LectureDuDossierDeSante;
import ca.vinaitsolution.telesoin.domain.sante.LigneDeMedication;
import ca.vinaitsolution.telesoin.domain.sante.ProblemeDeSante;
import ca.vinaitsolution.telesoin.domain.sante.ResumeSante;
import ca.vinaitsolution.telesoin.domain.sante.StatutAllergiqueDuDossier;
import java.util.List;

/**
 * Seule mise en œuvre de la porte d'entrée des autres contextes vers le dossier de santé (AD-36).
 *
 * <p>Elle rend des <strong>chaînes</strong>, pas des agrégats. C'est ce qui empêche l'aide à
 * l'interprétation, la chronologie ou le tableau de bord d'atteindre {@code ProblemeDeSante} et d'en
 * appeler une méthode de mutation — et c'est aussi ce qui garantit que le contenu transmis à un
 * rédacteur distant ne s'élargit pas par accident : ajouter un champ suppose de modifier
 * {@link ResumeSante}, donc d'y penser.
 *
 * <p>Aucun identifiant direct n'y figure : le résumé est fait pour sortir du système.
 */
public class ResumerLeDossierDeSante implements LectureDuDossierDeSante {

    private final DepotProblemes depotProblemes;
    private final DepotAllergies depotAllergies;
    private final DepotMedication depotMedication;
    private final ConsulterLesReferentiels referentiels;

    public ResumerLeDossierDeSante(DepotProblemes depotProblemes, DepotAllergies depotAllergies,
                                   DepotMedication depotMedication, ConsulterLesReferentiels referentiels) {
        this.referentiels = referentiels;
        this.depotProblemes = depotProblemes;
        this.depotAllergies = depotAllergies;
        this.depotMedication = depotMedication;
    }

    @Override
    public ResumeSante resume(ContexteAutorisation contexte, IdentifiantUsager usager) {
        List<String> problemes = depotProblemes.duDossier(contexte, usager).stream()
                .filter(ProblemeDeSante::estActif)
                .map(this::decrire)
                .toList();

        List<AllergieOuIntolerance> allergiesDuDossier = depotAllergies.duDossier(contexte, usager);
        ListesDesAllergies listes = ListesDesAllergies.de(referentiels, contexte.etablissement());
        List<String> allergies = allergiesDuDossier.stream()
                .filter(allergie -> allergie.statut().estOpposable())
                .sorted(listes.laPlusGraveDAbord())
                .map(allergie -> decrire(allergie, listes))
                .toList();

        Function<IdentifiantValeur, ValeurDeReferentiel> voies =
                referentiels.resolveur(contexte.etablissement(), LigneDeMedication.REFERENTIEL_DE_LA_VOIE);
        List<String> medication = depotMedication.duDossier(contexte, usager).stream()
                .filter(LigneDeMedication::estActive)
                .map(ligne -> decrire(ligne, voies))
                .toList();

        return new ResumeSante(problemes, allergies, medication,
                depotAllergies.statut(contexte, usager)
                        .map(statut -> statut.etat().libelle())
                        .orElse(StatutAllergiqueDuDossier.Etat.NON_DOCUMENTE.libelle()));
    }

    /**
     * Le codage accompagne le libellé quand il existe.
     *
     * <p>Utile au rédacteur distant, qui lit « I50 » sans ambiguïté là où « insuffisance cardiaque »
     * seul laisse ouvertes plusieurs entités cliniques.
     */
    private String decrire(ProblemeDeSante probleme) {
        return probleme.codification()
                .map(codification -> "%s (%s), constaté le %s".formatted(probleme.libelle(),
                        codification, probleme.constateA().toString().substring(0, 10)))
                .orElse("%s, constaté le %s".formatted(probleme.libelle(),
                        probleme.constateA().toString().substring(0, 10)));
    }

    private static String decrire(AllergieOuIntolerance allergie, ListesDesAllergies listes) {
        return "%s (%s) — %s".formatted(allergie.substance(), listes.categorie(allergie).libelles().francais(),
                listes.criticite(allergie).libelles().francais());
    }

    private static String decrire(LigneDeMedication ligne, Function<IdentifiantValeur, ValeurDeReferentiel> voies) {
        return "%s — %s, %s, depuis le %s".formatted(ligne.denominationSaisie(), ligne.posologie(),
                voies.apply(ligne.voie()).libelles().francais().toLowerCase(java.util.Locale.FRENCH),
                ligne.debutA().toString().substring(0, 10));
    }
}
