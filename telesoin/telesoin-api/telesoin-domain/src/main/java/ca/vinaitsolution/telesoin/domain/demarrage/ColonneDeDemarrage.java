package ca.vinaitsolution.telesoin.domain.demarrage;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Colonnes du fichier des données de démarrage (critère 19.13, ADR-0128) : le format est celui de Télésoin, documenté
 * et publié en gabarit, parce que les systèmes sources de l'organisme ne sont pas connus (Q-13.13). Chaque extraction
 * source se ramène à ces colonnes.
 *
 * <p>Les noms sont en minuscules : la lecture CSV partagée avec l'échange des référentiels (DYN-03) ramène l'en-tête en
 * minuscules. Une colonne inconnue fait refuser le fichier entier — une colonne « adresse » ignorée en silence laisserait
 * croire que les adresses ont été reprises.
 */
public enum ColonneDeDemarrage {

    NAM("nam", true, "TREL48031212"),
    NOM("nom", true, "Tremblay"),
    PRENOM("prenom", true, "Louise"),
    DATE_DE_NAISSANCE("date_de_naissance", true, "1948-03-12"),
    TELEPHONE("telephone", false, "418-555-0148"),
    COURRIEL("courriel", false, ""),
    PROTOCOLE("protocole", false, ""),
    VERSION_PROTOCOLE("version_protocole", false, ""),
    EQUIPE("equipe", false, "");

    private final String nom;
    private final boolean requise;
    private final String exemple;

    ColonneDeDemarrage(String nom, boolean requise, String exemple) {
        this.nom = nom;
        this.requise = requise;
        this.exemple = exemple;
    }

    public String nom() {
        return nom;
    }

    /** Requise dans l'en-tête et dans chaque ligne. Les colonnes du suivi le deviennent dès qu'un protocole est donné. */
    public boolean estRequise() {
        return requise;
    }

    /** Valeur de la ligne d'exemple du gabarit. */
    public String exemple() {
        return exemple;
    }

    public static Optional<ColonneDeDemarrage> parNom(String nom) {
        return Arrays.stream(values()).filter(colonne -> colonne.nom.equals(nom)).findFirst();
    }

    /** L'en-tête du gabarit, dans l'ordre documenté. */
    public static List<String> entete() {
        return Arrays.stream(values()).map(ColonneDeDemarrage::nom).toList();
    }

    /** La ligne d'exemple du gabarit : une identité seule, sans suivi. */
    public static List<String> ligneDExemple() {
        return Arrays.stream(values()).map(ColonneDeDemarrage::exemple).toList();
    }
}
