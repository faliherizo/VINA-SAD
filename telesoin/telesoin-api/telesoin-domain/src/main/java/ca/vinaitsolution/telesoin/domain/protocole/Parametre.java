package ca.vinaitsolution.telesoin.domain.protocole;

/**
 * Paramètre physiologique ou événement suivi, codifié en LOINC (décision d'architecture AD-08 :
 * le domaine ne connaît que des mesures normalisées, jamais le format propre à un fabricant).
 *
 * <p>La tension artérielle figure ici bien qu'absente de la liste préliminaire de l'avis : c'est la
 * recommandation n° 1 du document 8 de la réponse, les protocoles d'insuffisance cardiaque ne
 * pouvant s'en passer.
 */
public enum Parametre {
    POIDS("29463-7", Unite.KILOGRAMME, "Poids"),
    TEMPERATURE("8310-5", Unite.DEGRE_CELSIUS, "Température corporelle"),
    SATURATION_OXYGENE("59408-5", Unite.POURCENTAGE, "Saturation en oxygène"),
    FREQUENCE_CARDIAQUE("8867-4", Unite.PAR_MINUTE, "Fréquence cardiaque"),
    TENSION_SYSTOLIQUE("8480-6", Unite.MILLIMETRE_MERCURE, "Tension artérielle systolique"),
    TENSION_DIASTOLIQUE("8462-4", Unite.MILLIMETRE_MERCURE, "Tension artérielle diastolique"),
    GLYCEMIE("2339-0", Unite.MILLIMOLE_PAR_LITRE, "Glycémie capillaire"),
    PRISE_MEDICAMENT("", Unite.SANS_UNITE, "Prise de médicament"),
    CHUTE_DETECTEE("", Unite.SANS_UNITE, "Chute détectée"),
    ACTIVITE("", Unite.SANS_UNITE, "Activité ou mouvement");

    private final String codeLoinc;
    private final Unite uniteCanonique;
    private final String libelle;

    Parametre(String codeLoinc, Unite uniteCanonique, String libelle) {
        this.codeLoinc = codeLoinc;
        this.uniteCanonique = uniteCanonique;
        this.libelle = libelle;
    }

    public String codeLoinc() {
        return codeLoinc;
    }

    public Unite uniteCanonique() {
        return uniteCanonique;
    }

    public String libelle() {
        return libelle;
    }
}
