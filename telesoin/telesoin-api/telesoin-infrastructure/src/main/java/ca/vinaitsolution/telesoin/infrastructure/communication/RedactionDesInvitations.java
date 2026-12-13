package ca.vinaitsolution.telesoin.infrastructure.communication;

import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.MessageDInvitation;
import java.util.EnumMap;
import java.util.Map;
import java.util.ResourceBundle;
import org.springframework.web.util.HtmlUtils;

/**
 * Les textes des messages d'invitation au portail (US-644, critère 1.2), lus dans {@code i18n/invitations_*.properties}
 * : le courriel en texte brut et en HTML, le texto. Sous la marque VINA seulement, sans donnée clinique ni nom
 * d'établissement de santé. L'avis de suspension par fusion (US-647) suit la même forme, avec ses propres paragraphes
 * et l'adresse de connexion pour seul lien; l'invitation venue de la demande de l'usager (US-650), les siens, sans code
 * remis ailleurs.
 */
final class RedactionDesInvitations {

    /** Les paragraphes d'un courriel, avant et après son lien, et le libellé du lien. */
    private record Gabarit(String sujet, String[] avant, String bouton, String[] apres) {
    }

    private static final Gabarit INVITATION = new Gabarit("invitation.courriel.sujet",
            new String[] {"invitation.courriel.salutation", "invitation.courriel.introduction",
                "invitation.courriel.consigne"}, "invitation.courriel.bouton",
            new String[] {"invitation.courriel.code-ailleurs", "invitation.courriel.prudence",
                "invitation.courriel.pied"});
    /** US-650 : le lien d'une demande d'accès, sans code remis ailleurs, second facteur annoncé. */
    private static final Gabarit INVITATION_DE_LA_DEMANDE = new Gabarit("invitation.courriel.sujet",
            new String[] {"invitation.courriel.salutation", "invitation.demande.introduction",
                "invitation.demande.consigne"}, "invitation.courriel.bouton",
            new String[] {"invitation.demande.second-facteur", "invitation.demande.prudence",
                "invitation.courriel.pied"});
    private static final Gabarit AVIS_DE_FUSION = new Gabarit("avis-de-fusion.courriel.sujet",
            new String[] {"invitation.courriel.salutation", "avis-de-fusion.courriel.introduction",
                "avis-de-fusion.courriel.consigne"}, "avis-de-fusion.courriel.bouton",
            new String[] {"avis-de-fusion.courriel.prudence", "invitation.courriel.pied"});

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
        return texte(message.langue(), gabarit(message).sujet());
    }

    /** Le courriel du lien en texte brut : chaque paragraphe, puis le lien seul sur sa ligne. */
    String texteBrut(MessageDInvitation message) {
        Gabarit gabarit = gabarit(message);
        StringBuilder corps = new StringBuilder();
        for (String cle : gabarit.avant()) {
            corps.append(texte(message.langue(), cle)).append("\n\n");
        }
        corps.append(texte(message.langue(), gabarit.bouton())).append("\n")
                .append(message.valeur()).append("\n\n");
        for (String cle : gabarit.apres()) {
            corps.append(texte(message.langue(), cle)).append("\n\n");
        }
        return corps.toString().strip();
    }

    /** Le même courriel en HTML : langue déclarée, lien au libellé explicite, aucun contenu distant ni image. */
    String html(MessageDInvitation message) {
        LangueDeLInvitation langue = message.langue();
        Gabarit gabarit = gabarit(message);
        StringBuilder corps = new StringBuilder("<!DOCTYPE html><html lang=\"").append(langue.etiquette())
                .append("\"><head><meta charset=\"utf-8\"><title>").append(echapper(sujet(message)))
                .append("</title></head><body style=\"font-family:sans-serif;font-size:16px;color:#1a1a1a\">");
        for (String cle : gabarit.avant()) {
            corps.append("<p>").append(echapper(texte(langue, cle))).append("</p>");
        }
        corps.append("<p><a href=\"").append(echapper(message.valeur()))
                .append("\" style=\"color:#0b4f8a;font-weight:bold\">")
                .append(echapper(texte(langue, gabarit.bouton()))).append("</a></p>");
        for (String cle : gabarit.apres()) {
            corps.append("<p>").append(echapper(texte(langue, cle))).append("</p>");
        }
        return corps.append("</body></html>").toString();
    }

    /** Le texto : une phrase, la part et rien d'autre. */
    String texto(MessageDInvitation message) {
        return switch (message.part()) {
            case LIEN, LIEN_SANS_CODE -> texte(message.langue(), "invitation.texto.lien")
                    .replace("{{lien}}", message.valeur());
            case CODE -> texte(message.langue(), "invitation.texto.code").replace("{{code}}", message.valeur());
            case AVIS_DE_FUSION -> texte(message.langue(), "avis-de-fusion.texto")
                    .replace("{{lien}}", message.valeur());
        };
    }

    private static Gabarit gabarit(MessageDInvitation message) {
        return switch (message.part()) {
            case AVIS_DE_FUSION -> AVIS_DE_FUSION;
            case LIEN_SANS_CODE -> INVITATION_DE_LA_DEMANDE;
            case LIEN, CODE -> INVITATION;
        };
    }

    private static String echapper(String texte) {
        return HtmlUtils.htmlEscape(texte, "UTF-8");
    }
}
