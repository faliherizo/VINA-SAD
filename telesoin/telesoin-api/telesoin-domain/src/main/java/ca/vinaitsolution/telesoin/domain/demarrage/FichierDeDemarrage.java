package ca.vinaitsolution.telesoin.domain.demarrage;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Map;

/**
 * Un fichier de données de démarrage, déjà découpé en lignes nommées par l'en-tête (critère 19.13, ADR-0128).
 *
 * <p>Le fichier entier est refusé, et non ligne par ligne, quand c'est sa forme qui est en cause : aucune ligne, trop
 * de lignes, une colonne requise absente ou une colonne inconnue. Une faute propre à une ligne, elle, ne refuse que
 * cette ligne ({@link ControleDuDemarrage}).
 *
 * @param nom       nom du fichier, tel que l'a déposé la personne
 * @param empreinte SHA-256 hexadécimal du contenu reçu : deux rapports du même fichier se reconnaissent
 * @param lignes    lignes de données, numérotées comme dans le tableur (l'en-tête est la ligne 1)
 */
public record FichierDeDemarrage(String nom, String empreinte, List<Ligne> lignes) {

    /** Au-delà, la reprise se découpe en lots : un rapport de plus de 5 000 lignes ne se relit plus. */
    public static final int LIGNES_MAXIMUM = 5_000;

    /** Une ligne du fichier : son numéro dans le tableur, et ses cellules nommées par l'en-tête. */
    public record Ligne(int numero, Map<String, String> champs) {

        public Ligne {
            champs = Map.copyOf(champs);
        }

        /** La cellule, sans espaces autour; une cellule vide ou absente vaut {@code null}. */
        public String valeur(ColonneDeDemarrage colonne) {
            String brute = champs.get(colonne.nom());
            return brute == null || brute.isBlank() ? null : brute.strip();
        }
    }

    public FichierDeDemarrage {
        lignes = List.copyOf(lignes);
        if (lignes.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.demarrage.fichier-sans-ligne",
                    "Le fichier ne contient aucune ligne de données sous son en-tête.");
        }
        if (lignes.size() > LIGNES_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.demarrage.fichier-trop-long",
                    "Le fichier compte {{lignes}} lignes : découpez la reprise en lots de {{maximum}} lignes au plus.",
                    ParametreDeRefus.nombre("lignes", lignes.size()),
                    ParametreDeRefus.nombre("maximum", LIGNES_MAXIMUM));
        }
        exigerLEntete(lignes.getFirst().champs().keySet());
    }

    private static void exigerLEntete(java.util.Set<String> entete) {
        for (String colonne : entete) {
            if (ColonneDeDemarrage.parNom(colonne).isEmpty()) {
                throw new RegleMetierViolee("refus.domaine.demarrage.colonne-inconnue",
                        "La colonne « {{colonne}} » n'est pas du format de démarrage : retirez-la ou renommez-la selon "
                                + "le gabarit.", ParametreDeRefus.texte("colonne", colonne));
            }
        }
        for (ColonneDeDemarrage colonne : ColonneDeDemarrage.values()) {
            if (colonne.estRequise() && !entete.contains(colonne.nom())) {
                throw new RegleMetierViolee("refus.domaine.demarrage.colonne-requise-absente",
                        "La colonne requise « {{colonne}} » est absente de l'en-tête.",
                        ParametreDeRefus.texte("colonne", colonne.nom()));
            }
        }
    }
}
