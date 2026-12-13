package ca.vinaitsolution.telesoin.domain.usager;

/**
 * Les deux canaux d'une invitation au portail : celui du lien et celui du code de remise (US-644, ADR-0244).
 *
 * <p>La règle tient en deux phrases. <strong>Un lien qui voyage à distance laisse son code voyager ailleurs</strong> :
 * une boîte de courriel partagée ou un téléphone prêté ne doit pas suffire à prendre le compte. <strong>Le code ne
 * part jamais par courriel</strong> : c'est le canal le plus souvent partagé, et celui où l'hameçonnage imite le mieux
 * l'établissement. Un lien remis en main propre (lettre, code QR à l'écran) emporte son code par la même main : c'est
 * la présence du personnel qui fait alors la preuve.
 *
 * @param lien le canal du lien d'activation
 * @param code le canal du code de remise
 */
public record RemiseDeLInvitation(CanalDeRemise lien, CanalDeRemise code) {

    public RemiseDeLInvitation {
        if (lien == null || code == null) {
            throw RemiseDeLInvitationInvalide.canauxObligatoires();
        }
        if (code == CanalDeRemise.COURRIEL) {
            throw RemiseDeLInvitationInvalide.codeJamaisParCourriel();
        }
        if (lien.estADistance() && code == lien) {
            throw RemiseDeLInvitationInvalide.codeEtLienSurLeMemeCanal();
        }
        if (!lien.estADistance() && code != lien) {
            throw RemiseDeLInvitationInvalide.remiseEnMainPropreEmporteLeCode();
        }
    }

    /** Lien et code remis ensemble, en main propre : par lettre, ou à l'écran. */
    public static RemiseDeLInvitation enMainPropre(CanalDeRemise canal) {
        return new RemiseDeLInvitation(canal, canal);
    }

    /** Vrai si le lien part par un tiers : le personnel ne le voit pas. */
    public boolean lienEnvoye() {
        return lien.estADistance();
    }

    /** Vrai si le code part par un tiers (texto) : le personnel ne le voit pas. */
    public boolean codeEnvoye() {
        return code.estADistance();
    }

    /** Ce que retient le journal : les canaux, jamais le jeton ni le code. */
    public String precisionAuJournal() {
        return "remise : lien " + lien.name() + ", code " + code.name();
    }
}
