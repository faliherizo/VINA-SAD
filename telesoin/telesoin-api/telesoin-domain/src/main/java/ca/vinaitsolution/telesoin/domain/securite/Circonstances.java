package ca.vinaitsolution.telesoin.domain.securite;

/**
 * Rubrique ii) du signalement (10.23.05 b) : brève description des circonstances et, si elle est
 * connue, la cause. La cause est facultative ici : l'enquête la cherche, et le rapport post-événement
 * la consigne (10.23.05 c).
 */
public record Circonstances(String description, String cause) {

    public Circonstances {
        description = Textes.exiger(description, "ii) les circonstances");
        cause = Textes.facultatif(cause, "ii) la cause");
    }
}
