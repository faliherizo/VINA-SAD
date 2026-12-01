package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.time.DateTimeException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lecture d'un fichier d'usagers — CSV, texte délimité, ou export de tableur enregistré en texte.
 *
 * <p>Fonction pure du domaine : elle reçoit du texte et rend un compte rendu ligne par ligne. Aucune
 * écriture, aucune horloge, aucun accès réseau — un import se rejoue donc à volonté sur le même
 * fichier pour comprendre ce qui a été refusé.
 *
 * <p>Ce que l'expérience d'un import réel impose, et que ce lecteur applique :
 *
 * <ul>
 *   <li><strong>le séparateur se devine</strong>. Un fichier exporté depuis un tableur francophone
 *       est séparé par des points-virgules, un export anglophone par des virgules, un extrait de
 *       système hospitalier par des tabulations. Exiger un format précis garantit qu'on renvoie
 *       l'utilisateur à son tableur pour reformater — et qu'il abandonne ;</li>
 *   <li><strong>les en-têtes sont reconnus par leur sens</strong>, non par leur position. « NAM »,
 *       « no_assurance_maladie » et « numéro d'assurance maladie » désignent la même colonne, et
 *       l'ordre des colonnes varie d'un service à l'autre ;</li>
 *   <li><strong>une ligne fautive n'annule pas les autres.</strong> Sur deux cents lignes, une
 *       date mal formée ne doit pas rejeter les cent quatre-vingt-dix-neuf autres — mais elle doit
 *       être <em>nommée</em>, avec son numéro de ligne et la raison, sinon l'utilisateur croit
 *       l'import complet.</li>
 * </ul>
 */
public final class LectureDeFichierDUsagers {

    /** Au-delà, ce n'est plus un import mais une migration : elle se prépare, elle ne s'improvise pas. */
    public static final int LIGNES_MAXIMUM = 5_000;

    private static final char[] SEPARATEURS_CANDIDATS = {';', ',', '\t', '|'};

    /**
     * Synonymes admis par colonne.
     *
     * <p>Comparés sous forme <strong>compacte</strong> : minuscules, sans accents, sans espaces ni
     * ponctuation. « Date de naissance », « date_naissance » et « dateDeNaissance » se ramènent
     * ainsi au même mot, et l'on n'a pas à énumérer les variantes de mise en forme d'un même
     * intitulé — ce qui reviendrait à en oublier une.
     */
    private static final Map<String, List<String>> SYNONYMES = Map.of(
            "nam", List.of("nam", "noassurancemaladie", "numeroassurancemaladie",
                    "numerodassurancemaladie", "ramq", "assurancemaladie"),
            "nom", List.of("nom", "nomdefamille", "nomfamille", "famille", "lastname"),
            "prenom", List.of("prenom", "prenoms", "firstname", "given", "givenname"),
            "dateDeNaissance", List.of("datedenaissance", "datenaissance", "naissance", "ddn",
                    "birthdate", "dob"),
            "telephone", List.of("telephone", "tel", "notelephone", "phone", "telephoneprincipal"),
            "courriel", List.of("courriel", "email", "adressecourriel", "mail"));

    private LectureDeFichierDUsagers() {
    }

    /** Résultat d'une ligne : soit une identité lisible, soit un refus expliqué. */
    public record LigneLue(int numeroLigne, Usager.Identite identite, String refus) {

        public boolean estLisible() {
            return identite != null;
        }
    }

    public record Compte(List<LigneLue> lignes, String separateur, List<String> colonnesReconnues) {

        public Compte {
            lignes = lignes == null ? List.of() : List.copyOf(lignes);
            colonnesReconnues = colonnesReconnues == null ? List.of() : List.copyOf(colonnesReconnues);
        }

        public List<Usager.Identite> identitesLisibles() {
            return lignes.stream().filter(LigneLue::estLisible).map(LigneLue::identite).toList();
        }

        public List<LigneLue> refusees() {
            return lignes.stream().filter(ligne -> !ligne.estLisible()).toList();
        }
    }

    public static Compte lire(String contenu) {
        if (contenu == null || contenu.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.usager.fichier-vide", "Le fichier est vide.");
        }

        List<String> lignes = contenu.lines()
                .map(LectureDeFichierDUsagers::retirerMarqueDOrdre)
                .filter(ligne -> !ligne.isBlank())
                .toList();

        if (lignes.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.usager.fichier-contient-aucune-ligne",
                    "Le fichier ne contient aucune ligne.");
        }
        if (lignes.size() - 1 > LIGNES_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.usager.fichier-contient-plus-lignes-import-taille-prepare",
                    "Le fichier contient plus de {{lignesMaximum}} lignes : un import de cette taille se prépare avec l'équipe technique plutôt qu'en pleine journée de travail.",
                    ParametreDeRefus.texte("lignesMaximum", String.valueOf(LIGNES_MAXIMUM)));
        }

        char separateur = devinerLeSeparateur(lignes.getFirst());
        Map<String, Integer> colonnes = reconnaitreLesColonnes(decouper(lignes.getFirst(), separateur));

        for (String obligatoire : List.of("nam", "nom", "prenom", "dateDeNaissance")) {
            if (!colonnes.containsKey(obligatoire)) {
                throw new RegleMetierViolee("refus.domaine.usager.colonne-absente-tete-colonnes-reconnues",
                        "La colonne « {{obligatoire}} » est absente de l'en-tête. Colonnes reconnues : {{colonnes}}.",
                        ParametreDeRefus.texte("obligatoire", String.valueOf(obligatoire)),
                        ParametreDeRefus.texte("colonnes", String.valueOf(String.join(", ", colonnes.keySet()))));
            }
        }

        List<LigneLue> lues = new ArrayList<>();
        for (int rang = 1; rang < lignes.size(); rang++) {
            // Le numéro annoncé est celui du fichier tel que l'utilisateur le voit dans son
            // tableur : l'en-tête compte pour la ligne 1.
            lues.add(lireUneLigne(rang + 1, decouper(lignes.get(rang), separateur), colonnes));
        }
        return new Compte(lues, String.valueOf(separateur), List.copyOf(colonnes.keySet()));
    }

    /**
     * Lit une ligne, ou explique son refus.
     *
     * <p>Visible du paquet, et non privée, pour une seule raison : le second rattrapage ci-dessous
     * n'est atteignable par aucune entrée que {@link #lire} sait produire — les rangs de colonnes
     * viennent de l'en-tête, et toutes les erreurs connues lèvent {@link RegleMetierViolee}. C'est
     * précisément ce qui le rend indispensable et invérifiable à la fois : il couvre ce que les
     * constructeurs appelés lèveront demain. Le rendre atteignable par un test vaut mieux que de
     * garder un chemin de code dont personne ne sait s'il fait ce que son commentaire annonce.
     */
    static LigneLue lireUneLigne(int numero, List<String> valeurs, Map<String, Integer> colonnes) {
        try {
            NumeroAssuranceMaladie nam = new NumeroAssuranceMaladie(
                    valeurAt(valeurs, colonnes.get("nam")));

            return new LigneLue(numero, new Usager.Identite(
                    nam,
                    valeurAt(valeurs, colonnes.get("nom")),
                    valeurAt(valeurs, colonnes.get("prenom")),
                    date(valeurAt(valeurs, colonnes.get("dateDeNaissance"))),
                    valeurAt(valeurs, colonnes.get("telephone")),
                    valeurAt(valeurs, colonnes.get("courriel"))), null);
        } catch (RegleMetierViolee refus) {
            return new LigneLue(numero, null, refus.getMessage());
        } catch (RuntimeException imprevu) {
            // Une ligne illisible est refusée, jamais propagée : sur deux cents lignes, une seule
            // anomalie ne doit pas faire échouer l'import entier.
            return new LigneLue(numero, null, "Ligne illisible.");
        }
    }

    /**
     * Interprète une date écrite comme les gens l'écrivent.
     *
     * <p>Trois formes couvrent ce qu'on rencontre : la forme normalisée {@code AAAA-MM-JJ}, la forme
     * française {@code JJ/MM/AAAA}, et la même avec des tirets. Refuser les deux dernières
     * renverrait l'utilisateur reformater son fichier, ce qu'il fera mal.
     */
    private static LocalDate date(String valeur) {
        // Pas de contrôle sur une chaîne blanche : l'unique appelant est valeurAt, qui rend déjà
        // null pour une cellule vide. Le rajouter serait une branche que rien ne peut atteindre.
        if (valeur == null) {
            throw new RegleMetierViolee("refus.domaine.usager.date-naissance-absente", "Date de naissance absente.");
        }
        String propre = valeur.strip();
        try {
            if (propre.matches("\\d{4}-\\d{2}-\\d{2}")) {
                return LocalDate.parse(propre);
            }
            if (propre.matches("\\d{2}[/-]\\d{2}[/-]\\d{4}")) {
                String[] morceaux = propre.split("[/-]");
                return LocalDate.of(Integer.parseInt(morceaux[2]), Integer.parseInt(morceaux[1]),
                        Integer.parseInt(morceaux[0]));
            }
        } catch (DateTimeException | NumberFormatException illisible) {
            // DateTimeException et non DateTimeParseException : « 32/13/1948 » passe
            // l'expression régulière et échoue dans LocalDate.of, qui lève la classe
            // parente. Ne rattraper que la sous-classe renvoyait ce cas — le plus
            // courant — au refus générique « Ligne illisible », sans citer la valeur
            // que la personne doit retrouver dans son tableur.
            throw new RegleMetierViolee("refus.domaine.usager.date-naissance-illisible",
                    "Date de naissance illisible : « {{propre}} ».",
                    ParametreDeRefus.texte("propre", String.valueOf(propre)));
        }
        throw new RegleMetierViolee("refus.domaine.usager.date-naissance-format-inattendu-attendu-aaaa-mm",
                "Date de naissance au format inattendu : « {{propre}} ». Attendu : AAAA-MM-JJ ou JJ/MM/AAAA.",
                ParametreDeRefus.texte("propre", String.valueOf(propre)));
    }

    /**
     * Devine le séparateur en comptant les occurrences dans l'en-tête.
     *
     * <p>Le plus fréquent l'emporte. Un nom de colonne contenant une virgule fausserait le compte,
     * mais un en-tête bien formé n'en contient pas — et si le compte se trompe, la reconnaissance
     * des colonnes échoue aussitôt avec un message qui nomme ce qu'elle a compris.
     */
    private static char devinerLeSeparateur(String entete) {
        char retenu = ';';
        long meilleur = 0;
        for (char candidat : SEPARATEURS_CANDIDATS) {
            long compte = entete.chars().filter(caractere -> caractere == candidat).count();
            if (compte > meilleur) {
                meilleur = compte;
                retenu = candidat;
            }
        }
        if (meilleur == 0) {
            throw new RegleMetierViolee(
                    "refus.domaine.usager.aucun-separateur-reconnu-tete-separateurs-admis", "Aucun séparateur reconnu dans l'en-tête. Séparateurs admis : point-virgule, "
                            + "virgule, tabulation ou barre verticale.");
        }
        return retenu;
    }

    private static Map<String, Integer> reconnaitreLesColonnes(List<String> entetes) {
        Map<String, Integer> colonnes = new LinkedHashMap<>();
        for (int rang = 0; rang < entetes.size(); rang++) {
            String normalise = normaliser(entetes.get(rang));
            for (Map.Entry<String, List<String>> candidat : SYNONYMES.entrySet()) {
                if (candidat.getValue().contains(normalise)) {
                    colonnes.putIfAbsent(candidat.getKey(), rang);
                }
            }
        }
        return colonnes;
    }

    /** Découpage minimal, guillemets compris : un nom composé peut être encadré. */
    private static List<String> decouper(String ligne, char separateur) {
        List<String> valeurs = new ArrayList<>();
        StringBuilder courante = new StringBuilder();
        boolean entreGuillemets = false;

        for (int index = 0; index < ligne.length(); index++) {
            char caractere = ligne.charAt(index);
            if (caractere == '"') {
                // Deux guillemets consécutifs à l'intérieur d'un champ encadré valent un guillemet.
                if (entreGuillemets && index + 1 < ligne.length() && ligne.charAt(index + 1) == '"') {
                    courante.append('"');
                    index++;
                } else {
                    entreGuillemets = !entreGuillemets;
                }
            } else if (caractere == separateur && !entreGuillemets) {
                valeurs.add(courante.toString());
                courante.setLength(0);
            } else {
                courante.append(caractere);
            }
        }
        valeurs.add(courante.toString());
        return valeurs;
    }

    private static String valeurAt(List<String> valeurs, Integer rang) {
        if (rang == null || rang >= valeurs.size()) {
            return null;
        }
        String valeur = valeurs.get(rang).strip();
        return valeur.isEmpty() ? null : valeur;
    }

    /** Retire la marque d'ordre des octets, que tout export de tableur Windows place en tête. */
    private static String retirerMarqueDOrdre(String ligne) {
        return ligne.startsWith("\uFEFF") ? ligne.substring(1) : ligne;
    }

    /**
     * Ramène un intitulé de colonne à sa forme compacte.
     *
     * <p>Tout ce qui n'est pas lettre ou chiffre disparaît : espaces, tirets, soulignés, apostrophes
     * et guillemets. « Numéro d'assurance maladie » et « numero_assurance_maladie » deviennent alors
     * le même mot, et une variante de ponctuation ne fait plus échouer un import.
     */
    private static String normaliser(String entete) {
        return java.text.Normalizer.normalize(entete.strip().toLowerCase(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^a-z0-9]", "");
    }

    /** Colonnes attendues, telles qu'on les documente à l'écran. */
    public static List<String> colonnesAttendues() {
        return Arrays.asList("nam", "nom", "prenom", "dateDeNaissance", "telephone", "courriel");
    }
}
