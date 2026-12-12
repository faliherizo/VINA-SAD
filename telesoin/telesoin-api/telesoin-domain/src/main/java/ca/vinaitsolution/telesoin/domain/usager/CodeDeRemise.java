package ca.vinaitsolution.telesoin.domain.usager;

import java.util.Locale;
import java.util.UUID;

/**
 * Le code de remise d'une invitation au portail, en clair (US-642, ADR-0244) : huit caractères, donnés à l'usager en
 * personne, au téléphone ou par lettre, sur un autre canal que le lien. Alphabet de 32 signes sans caractère ambigu
 * (ni 0 ni O, ni 1 ni I) : le code se lit à voix haute et se recopie à la main. La base n'en garde que l'empreinte, salée de
 * l'identifiant de l'invitation.
 */
public record CodeDeRemise(String valeur) {

    static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    static final int LONGUEUR = 8;

    /** Un code neuf : chaque octet choisit un signe par ses cinq bits de poids faible, sans biais (32 signes). */
    public static CodeDeRemise tirer(AleaDesInvitations alea) {
        byte[] octets = alea.octets(LONGUEUR);
        StringBuilder code = new StringBuilder(LONGUEUR);
        for (byte octet : octets) {
            code.append(ALPHABET.charAt(octet & (ALPHABET.length() - 1)));
        }
        return new CodeDeRemise(code.toString());
    }

    /**
     * Le code tel que l'usager l'a saisi (US-643) : sans espace ni trait d'union, en majuscules, comme il se dicte au
     * téléphone ou se recopie d'une lettre. Aucune forme n'est exigée : un code mal formé est simplement faux.
     */
    public static CodeDeRemise saisi(String saisie) {
        return new CodeDeRemise(saisie == null ? "" : saisie.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT));
    }

    /** Vrai si ce code est celui de l'invitation; la comparaison prend le même temps, juste ou non. */
    public boolean correspondA(EmpreinteDeSecret empreinte, UUID invitation) {
        return empreinte.correspondA(invitation + ":" + valeur);
    }

    /** L'empreinte du code, salée de l'invitation : deux invitations au même code n'ont pas la même empreinte. */
    public EmpreinteDeSecret empreinte(UUID invitation) {
        return EmpreinteDeSecret.de(invitation + ":" + valeur);
    }

    /** Masqué : un code n'apparaît dans aucun journal, aucune trace d'exception. */
    @Override
    public String toString() {
        return "CodeDeRemise[masqué]";
    }
}
