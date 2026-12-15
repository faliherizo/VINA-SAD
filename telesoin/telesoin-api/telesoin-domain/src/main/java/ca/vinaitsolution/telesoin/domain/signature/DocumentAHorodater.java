package ca.vinaitsolution.telesoin.domain.signature;

import java.util.Arrays;
import java.util.Optional;

/**
 * Ce qui se signe dans Télésoin, et l'horodatage que l'analyse document par document lui recommande (US-653, ADR-0273).
 * L'établissement change cette valeur par paramètre (DYN-05), un par document.
 *
 * <p>Le critère : la date est-elle elle-même un enjeu de preuve, et l'horloge de Télésoin pourrait-elle être contestée?
 */
public enum DocumentAHorodater {

    /** Le plan engage l'équipe et l'usager à compter d'une date : ses versions successives s'opposent par leur date. */
    VERSION_DE_PLAN("version-de-plan", "horodatageVersionDePlan", ExigenceDHorodatage.SI_OFFERT),
    /** Une évaluation remplie et signée par son auteur : la signature suffit. */
    FICHE_DE_FORMULAIRE("fiche-de-formulaire", "horodatageFicheDeFormulaire", ExigenceDHorodatage.NON_REQUIS),
    /** La note est datée et signée par son auteur, puis figée par son empreinte : la signature suffit. */
    NOTE_D_INTERVENTION("note-d-intervention", "horodatageNoteDIntervention", ExigenceDHorodatage.NON_REQUIS),
    /** Un addenda s'écrit après coup : c'est sa date, plus que son contenu, qui se conteste. */
    ADDENDA_DE_NOTE("addenda-de-note", "horodatageAddendaDeNote", ExigenceDHorodatage.SI_OFFERT),
    /** L'usager signe à la main, sur place, devant l'intervenant : la signature suffit. */
    CONFIRMATION_DE_SERVICE("confirmation-de-service", "horodatageConfirmationDeService",
            ExigenceDHorodatage.NON_REQUIS),
    /** L'archive quitte Télésoin et se vérifie sans lui, parfois des années après la fin du contrat. */
    MANIFESTE_D_EXPORT("manifeste-d-export", "horodatageManifesteDExport", ExigenceDHorodatage.SI_OFFERT);

    private final String code;
    private final String parametre;
    private final ExigenceDHorodatage recommandee;

    DocumentAHorodater(String code, String parametre, ExigenceDHorodatage recommandee) {
        this.code = code;
        this.parametre = parametre;
        this.recommandee = recommandee;
    }

    public String code() {
        return code;
    }

    /** La clé du paramètre de l'établissement qui règle l'horodatage de ce document. */
    public String parametre() {
        return parametre;
    }

    /** Ce que recommande l'analyse : le défaut du paramètre. */
    public ExigenceDHorodatage recommandee() {
        return recommandee;
    }

    /**
     * Le document de ce type signable. Un type signable sans règle d'horodatage est un oubli de conception, que
     * l'essai d'architecture relève avant la livraison.
     */
    public static DocumentAHorodater duType(TypeDeDocument type) {
        return Arrays.stream(values()).filter(document -> document.code.equals(type.code())).findFirst()
                .orElseThrow(() -> new IllegalStateException("Le type de document « %s » n'a pas de règle d'horodatage."
                        .formatted(type.code())));
    }

    public static Optional<DocumentAHorodater> duParametre(String parametre) {
        return Arrays.stream(values()).filter(document -> document.parametre.equals(parametre)).findFirst();
    }
}
