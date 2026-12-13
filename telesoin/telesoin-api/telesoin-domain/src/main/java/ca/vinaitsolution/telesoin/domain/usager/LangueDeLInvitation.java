package ca.vinaitsolution.telesoin.domain.usager;

import java.util.Locale;

/**
 * La langue des messages d'invitation (US-644, critère 1.2) : celle que la personne invitée lira. Le français du
 * Canada par défaut (Charte de la langue française); l'anglais sur demande.
 */
public enum LangueDeLInvitation {

    FRANCAIS(Locale.CANADA_FRENCH),
    ANGLAIS(Locale.CANADA);

    private final Locale locale;

    LangueDeLInvitation(Locale locale) {
        this.locale = locale;
    }

    public Locale locale() {
        return locale;
    }

    /** L'étiquette IETF de la langue : {@code fr-CA} ou {@code en-CA}. */
    public String etiquette() {
        return locale.toLanguageTag();
    }

    /** La langue d'une étiquette ({@code en-CA}, {@code en}) : l'anglais s'il est demandé, le français sinon. */
    public static LangueDeLInvitation depuisEtiquette(String etiquette) {
        return etiquette != null && etiquette.strip().toLowerCase(Locale.ROOT).startsWith("en") ? ANGLAIS : FRANCAIS;
    }
}
