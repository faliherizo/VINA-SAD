package ca.vinaitsolution.telesoin.domain.interfacage;

import java.util.Objects;

/**
 * Le refus d'un message HL7 v2, avec ce qu'il faut pour l'accuser (critère 19.6, ADR-0063) : le code de la table
 * 0357, le segment en cause, une description qui dit quoi corriger, et l'accusé qui en découle (AE ou AR).
 */
public class RefusHl7 extends RuntimeException {

    private final transient CodeDErreurHl7 code;
    private final transient CodeDAccuse accuse;
    private final String segment;

    public RefusHl7(CodeDAccuse accuse, CodeDErreurHl7 code, String segment, String description) {
        super(Objects.requireNonNull(description));
        if (accuse == CodeDAccuse.AA) {
            throw new IllegalArgumentException("Un refus ne s'accuse pas comme accepté.");
        }
        this.accuse = Objects.requireNonNull(accuse);
        this.code = Objects.requireNonNull(code);
        this.segment = segment == null ? "" : segment;
    }

    /** Un rejet : rien n'est pris en charge. */
    public static RefusHl7 rejet(CodeDErreurHl7 code, String segment, String description) {
        return new RefusHl7(CodeDAccuse.AR, code, segment, description);
    }

    /** Une erreur de contenu : le message est consigné, et peut être repris. */
    public static RefusHl7 erreur(CodeDErreurHl7 code, String segment, String description) {
        return new RefusHl7(CodeDAccuse.AE, code, segment, description);
    }

    public CodeDErreurHl7 code() {
        return code;
    }

    public CodeDAccuse accuse() {
        return accuse;
    }

    /** Le segment en cause, ou vide s'il s'agit du message entier. */
    public String segment() {
        return segment;
    }
}
