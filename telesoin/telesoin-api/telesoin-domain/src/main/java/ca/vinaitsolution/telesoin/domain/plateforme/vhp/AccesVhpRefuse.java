package ca.vinaitsolution.telesoin.domain.plateforme.vhp;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;

/**
 * L'établissement relève d'un tenant de la plateforme VHP où le module SAD n'est pas ouvert, ou dont l'état ne peut pas
 * être vérifié (US-639). Les deux refusent; ils se disent autrement, parce que le geste utile diffère : s'adresser à
 * son administration, ou réessayer.
 */
public class AccesVhpRefuse extends AccesRefuse {

    /** Codes stables, lus par les interfaces sans analyser le message. */
    public static final String CODE_INACTIF = "erreur.module-vhp-inactif";
    public static final String CODE_INVERIFIABLE = "erreur.module-vhp-inverifiable";

    private final boolean passager;

    private AccesVhpRefuse(String cle, String gabarit, boolean passager) {
        super(cle, gabarit);
        this.passager = passager;
    }

    public static AccesVhpRefuse inactif() {
        return new AccesVhpRefuse("refus.domaine.plateforme.module-vhp-inactif",
                "Le module Soutien à domicile n'est pas activé pour votre établissement sur la plateforme VHP. "
                        + "Adressez-vous à l'administration de votre établissement.", false);
    }

    public static AccesVhpRefuse inverifiable() {
        return new AccesVhpRefuse("refus.domaine.plateforme.module-vhp-inverifiable",
                "L'accès de votre établissement au module Soutien à domicile ne peut pas être vérifié pour le moment. "
                        + "Réessayez dans quelques minutes.", true);
    }

    /** Vrai si réessayer plus tard peut suffire. */
    public boolean estPassager() {
        return passager;
    }

    public String code() {
        return passager ? CODE_INVERIFIABLE : CODE_INACTIF;
    }

    /** Le code sans son préfixe : l'issue écrite dans l'adresse de retour d'une connexion institutionnelle. */
    public String issue() {
        return code().substring("erreur.".length());
    }
}
