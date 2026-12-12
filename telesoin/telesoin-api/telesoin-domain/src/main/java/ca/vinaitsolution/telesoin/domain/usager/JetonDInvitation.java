package ca.vinaitsolution.telesoin.domain.usager;

import java.util.Base64;

/**
 * Le jeton d'une invitation au portail, en clair (US-642, ADR-0244) : 128 bits d'aléa cryptographique, en base 64
 * pour adresse. Il ne vit que le temps de sa remise; la base n'en garde que l'{@link EmpreinteDeSecret}.
 */
public record JetonDInvitation(String valeur) {

    /** 128 bits : au-delà de toute énumération, et le jeton reste court dans un lien. */
    static final int OCTETS = 16;

    /** Un jeton neuf. */
    public static JetonDInvitation tirer(AleaDesInvitations alea) {
        return new JetonDInvitation(Base64.getUrlEncoder().withoutPadding().encodeToString(alea.octets(OCTETS)));
    }

    public EmpreinteDeSecret empreinte() {
        return EmpreinteDeSecret.de(valeur);
    }

    /** Masqué : un jeton n'apparaît dans aucun journal, aucune trace d'exception. */
    @Override
    public String toString() {
        return "JetonDInvitation[masqué]";
    }
}
