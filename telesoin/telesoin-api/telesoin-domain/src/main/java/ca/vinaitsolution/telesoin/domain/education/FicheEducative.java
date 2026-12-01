package ca.vinaitsolution.telesoin.domain.education;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * Fiche de contenu éducatif remise à un usager (section 8 et 10.4 de l'avis).
 *
 * <p>Décision d'architecture AD-23. Une fiche est <strong>versionnée</strong> comme un protocole ou
 * un questionnaire, et pour la même raison : il doit rester possible de dire, quatorze mois plus
 * tard, quel texte exact un usager a eu sous les yeux le jour où il a modifié son comportement. Une
 * bibliothèque de fiches modifiables sur place rendrait cette question sans réponse.
 *
 * <p>Le contenu est du texte structuré simple, volontairement pauvre : titres, paragraphes, listes.
 * Ni script, ni style, ni ressource distante — une fiche est lue par des usagers âgés sur des
 * appareils modestes et parfois hors ligne, et tout ce qui doit être chargé depuis ailleurs est une
 * fiche qui ne s'affiche pas.
 */
public record FicheEducative(String code, int numeroVersion, IdentifiantEtablissement etablissement,
                             String titre, String resume, String contenu, String langue,
                             Instant publieeA, String publieePar) {

    private static final int LONGUEUR_MAXIMALE = 20_000;

    public FicheEducative {
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.education.code-fiche-obligatoire",
                    "Le code de la fiche est obligatoire.");
        }
        if (numeroVersion < 1) {
            throw new RegleMetierViolee("refus.domaine.education.numero-version-fiche-commence-1",
                    "Le numéro de version d'une fiche commence à 1.");
        }
        if (etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.education.fiche-appartient-toujours-etablissement",
                    "Une fiche appartient toujours à un établissement.");
        }
        if (titre == null || titre.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.education.titre-fiche-obligatoire",
                    "Le titre de la fiche est obligatoire.");
        }
        if (contenu == null || contenu.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.education.fiche-sans-contenu-apprend-rien",
                    "Une fiche sans contenu n'apprend rien.");
        }
        if (contenu.length() > LONGUEUR_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.education.fiche-peut-depasser-caracteres",
                    "Une fiche ne peut pas dépasser {{longueurMaximale}} caractères.",
                    ParametreDeRefus.texte("longueurMaximale", String.valueOf(LONGUEUR_MAXIMALE)));
        }
        if (contenu.matches("(?is).*<\\s*(script|iframe|object|embed|link)\\b.*")) {
            throw new RegleMetierViolee("refus.domaine.education.contenu-educatif-peut-embarquer-script-ni-ressource",
                    "Le contenu éducatif ne peut pas embarquer de script ni de ressource distante.");
        }
        if (publieeA == null) {
            throw new RegleMetierViolee("refus.domaine.education.date-publication-obligatoire",
                    "La date de publication est obligatoire.");
        }
        if (publieePar == null || publieePar.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.education.publication-toujours-imputable",
                    "Une publication est toujours imputable.");
        }
        code = code.trim().toUpperCase();
        langue = langue == null || langue.isBlank() ? "fr-CA" : langue.trim();
    }
}
