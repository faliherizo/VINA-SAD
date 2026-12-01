package ca.vinaitsolution.telesoin.domain.incident;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;

/**
 * Une notification de la supervision, telle que reçue (Devis 13.8, 14.4; ADR-0100) : quelle alerte, de quelle
 * gravité, déclenchée quand et, si elle est résolue, rétablie quand. Le registre les garde toutes, en ajout seul;
 * l'incident se lit en les regroupant ({@link IncidentDExploitation}).
 *
 * @param alerte   le nom de la règle d'alerte (par exemple {@code TelesoinSondeSynthetiqueEnEchec})
 * @param resume   ce que la règle dit de la situation, sans renseignement de personne
 * @param retabliA l'instant de la résolution, présent si et seulement si le signal est {@link EtatDuSignal#RESOLU}
 * @param recuA    l'instant de la réception par Télésoin, de son horloge
 */
public record SignalDAlerte(EmpreinteDAlerte empreinte, String alerte, GraviteDIncident gravite, EtatDuSignal etat,
                            String resume, Instant debutA, Optional<Instant> retabliA, Instant recuA) {

    static final int LONGUEUR_DU_NOM = 128;
    static final int LONGUEUR_DU_RESUME = 1000;

    public SignalDAlerte {
        if (empreinte == null || gravite == null || etat == null || debutA == null || recuA == null) {
            throw new RegleMetierViolee("refus.domaine.incident.signal-alerte-porte-empreinte-gravite-etat-debut",
                    "Un signal d'alerte porte son empreinte, sa gravité, son état, son début et "
                    + "sa réception.");
        }
        alerte = texte(alerte, LONGUEUR_DU_NOM, "Le nom de l'alerte");
        resume = resume == null ? "" : resume.strip();
        resume = resume.length() > LONGUEUR_DU_RESUME ? resume.substring(0, LONGUEUR_DU_RESUME) : resume;
        retabliA = retabliA == null ? Optional.empty() : retabliA;
        exigerUnRetablissementCoherent(etat, debutA, retabliA);
    }

    private static String texte(String valeur, int longueur, String quoi) {
        if (valeur == null || valeur.isBlank() || valeur.strip().length() > longueur) {
            throw new RegleMetierViolee("refus.domaine.incident.obligatoire-compte-plus-caracteres",
                    "{{quoi}} est obligatoire et compte au plus {{longueur}} caractères.",
                    ParametreDeRefus.texte("quoi", String.valueOf(quoi)),
                    ParametreDeRefus.texte("longueur", String.valueOf(longueur)));
        }
        return valeur.strip();
    }

    private static void exigerUnRetablissementCoherent(EtatDuSignal etat, Instant debutA, Optional<Instant> retabliA) {
        if ((etat == EtatDuSignal.RESOLU) != retabliA.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.incident.signal-resolu-porte-instant-retablissement-signal-declenche",
                    "Un signal résolu porte l'instant du rétablissement; un signal déclenché, aucun.");
        }
        if (retabliA.filter(retabli -> retabli.isBefore(debutA)).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.incident.alerte-peut-etre-retablie-avant-avoir-commence",
                    "Une alerte ne peut être rétablie avant d'avoir commencé.");
        }
    }
}
