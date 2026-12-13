package ca.vinaitsolution.telesoin.infrastructure.communication;

import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.MessageDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.PartDeLInvitation;
import java.util.EnumMap;
import java.util.Map;
import java.util.ResourceBundle;
import org.springframework.web.util.HtmlUtils;

/**
 * Les textes des messages d'invitation au portail (US-644, critère 1.2), lus dans {@code i18n/invitations_*.properties}
 * : le courriel en texte brut et en HTML, le texto. Sous la marque VINA seulement, sans donnée clinique ni nom
 * d'établissement de santé.
 */
final class RedactionDesInvitations {

    private static final String[] PARAGRAPHES_AVANT_LE_LIEN = {"invitation.courriel.salutation",
        "invitation.courriel.introduction", "invitation.courriel.consigne"};
    private static final String[] PARAGRAPHES_APRES_LE_LIEN = {"invitation.courriel.code-ailleurs",
        "invitation.courriel.prudence", "invitation.courriel.pied"};
    /** US-650 : le lien d'une demande d'accès, sans code remis ailleurs, second facteur annoncé. */
    private static final String[] AVANT_LE_LIEN_DE_LA_DEMANDE = {"invitation.courriel.salutation",
        "invitation.demande.introduction", "invitation.demande.consigne"};
    private static final String[] APRES_LE_LIEN_DE_LA_DEMANDE = {"invitation.demande.second-facteur",
        "invitation.demande.prudence", "invitation.courriel.pied"};

    private final Map<LangueDeLInvitation, ResourceBundle> textes = new EnumMap<>(LangueDeLInvitation.class);

    RedactionDesInvitations() {
        for (LangueDeLInvitation langue : LangueDeLInvitation.values()) {
            textes.put(langue, ResourceBundle.getBundle("i18n/invitations", langue.locale(),
                    ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES)));
        }
    }

    String texte(LangueDeLInvitation langue, String cle) {
        return textes.get(langue).getString(cle);
    }

    String sujet(MessageDInvitation message) {
        return texte(message.langue(), "invitation.courriel.sujet");
    }

    /** Le courriel du lien en texte brut : chaque paragraphe, puis le lien seul sur sa ligne. */
    String texteBrut(MessageDInvitation message) {
        StringBuilder corps = new StringBuilder();
        for (String cle : avantLeLien(message)) {
            corps.append(texte(message.langue(), cle)).append("\n\n");
        }
        corps.append(texte(message.langue(), "invitation.courriel.bouton")).append("\n")
                .append(message.valeur()).append("\n\n");
        for (String cle : apresLeLien(message)) {
            corps.append(texte(message.langue(), cle)).append("\n\n");
        }
        return corps.toString().strip();
    }

    /** Le même courriel en HTML : langue déclarée, lien au libellé explicite, aucun contenu distant ni image. */
    String html(MessageDInvitation message) {
        LangueDeLInvitation langue = message.langue();
        StringBuilder corps = new StringBuilder("<!DOCTYPE html><html lang=\"").append(langue.etiquette())
                .append("\"><head><meta charset=\"utf-8\"><title>").append(echapper(sujet(message)))
                .append("</title></head><body style=\"font-family:sans-serif;font-size:16px;color:#1a1a1a\">");
        for (String cle : avantLeLien(message)) {
            corps.append("<p>").append(echapper(texte(langue, cle))).append("</p>");
        }
        corps.append("<p><a href=\"").append(echapper(message.valeur()))
                .append("\" style=\"color:#0b4f8a;font-weight:bold\">")
                .append(echapper(texte(langue, "invitation.courriel.bouton"))).append("</a></p>");
        for (String cle : apresLeLien(message)) {
            corps.append("<p>").append(echapper(texte(langue, cle))).append("</p>");
        }
        return corps.append("</body></html>").toString();
    }

    /** Le texto : une phrase, la part et rien d'autre. */
    String texto(MessageDInvitation message) {
        boolean lien = message.part().estUnLien();
        return texte(message.langue(), lien ? "invitation.texto.lien" : "invitation.texto.code")
                .replace(lien ? "{{lien}}" : "{{code}}", message.valeur());
    }

    private static String[] avantLeLien(MessageDInvitation message) {
        return message.part() == PartDeLInvitation.LIEN_SANS_CODE ? AVANT_LE_LIEN_DE_LA_DEMANDE
                : PARAGRAPHES_AVANT_LE_LIEN;
    }

    private static String[] apresLeLien(MessageDInvitation message) {
        return message.part() == PartDeLInvitation.LIEN_SANS_CODE ? APRES_LE_LIEN_DE_LA_DEMANDE
                : PARAGRAPHES_APRES_LE_LIEN;
    }

    private static String echapper(String texte) {
        return HtmlUtils.htmlEscape(texte, "UTF-8");
    }
}
