package ca.vinaitsolution.telesoin.domain.sante;

import java.util.List;

/**
 * Ce que les autres contextes voient du dossier de santé — et rien d'autre.
 *
 * <p>Décision d'architecture AD-36. Le contenu est <strong>figé et textuel</strong> : aucun agrégat
 * du dossier de santé ne circule hors de son contexte. Sans cette couture, le premier besoin d'un
 * champ supplémentaire ferait voyager {@code ProblemeDeSante} dans tout le code, et le contexte
 * cesserait d'en être un en trois itérations.
 *
 * <p>Y ajouter un champ est donc un geste délibéré : il faut modifier ce record, donc y penser. La
 * règle est vérifiée par un test d'architecture, non par la relecture — une consigne se contourne en
 * toute bonne foi un vendredi après-midi, une construction qui échoue, non.
 *
 * <p>Aucun identifiant direct n'y figure : ni nom, ni numéro d'assurance maladie, ni date de
 * naissance. Le résumé est transmis tel quel à l'aide à l'interprétation, y compris lorsque le
 * rédacteur est distant.
 */
public record ResumeSante(List<String> problemesActifs, List<String> allergies,
                          List<String> medicationActive, String statutAllergique) {

    public ResumeSante {
        problemesActifs = problemesActifs == null ? List.of() : List.copyOf(problemesActifs);
        allergies = allergies == null ? List.of() : List.copyOf(allergies);
        medicationActive = medicationActive == null ? List.of() : List.copyOf(medicationActive);
    }

    /** Dossier de santé encore vide : la lecture des mesures reste possible, sans contexte. */
    public static ResumeSante vide() {
        return new ResumeSante(List.of(), List.of(), List.of(),
                StatutAllergiqueDuDossier.Etat.NON_DOCUMENTE.libelle());
    }

    public boolean estVide() {
        return problemesActifs.isEmpty() && allergies.isEmpty() && medicationActive.isEmpty();
    }
}
