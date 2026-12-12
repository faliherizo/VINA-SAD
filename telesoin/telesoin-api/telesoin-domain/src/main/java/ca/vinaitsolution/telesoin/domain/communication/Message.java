package ca.vinaitsolution.telesoin.domain.communication;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.UUID;

/**
 * Message échangé dans le fil d'un usager (section 10.6 de l'avis).
 *
 * <p>Décision d'architecture AD-20 : la messagerie est <strong>interne</strong>. Les messages ne
 * quittent jamais la plateforme ; les canaux externes servent uniquement à prévenir qu'un message
 * attend. C'est ce qui rend exhaustive la journalisation des communications exigée par l'avis — un
 * message parti par courriel y échapperait.
 *
 * <p>Fait en écriture seule : ni modification ni suppression. Un message clinique effacé rendrait
 * l'historique du suivi impossible à reconstituer, ce qui est précisément ce que la traçabilité de la
 * section 17 cherche à empêcher.
 */
public record Message(UUID identifiant, IdentifiantUsager usager,
                      IdentifiantEtablissement etablissement, String auteur, RoleAuteur roleAuteur,
                      String contenu, Instant envoyeA, Instant luA) {

    private static final int LONGUEUR_MAXIMALE = 4000;

    /** Qui parle. La distinction est exigée à la section 10.5 : professionnel, usager, proche. */
    public enum RoleAuteur {
        INTERVENANT("Intervenant"),
        USAGER("Usager"),
        PROCHE_AIDANT("Proche aidant"),
        PERSONNEL_MILIEU_VIE("Personnel du milieu de vie");

        private final String libelle;

        RoleAuteur(String libelle) {
            this.libelle = libelle;
        }

        public String libelle() {
            return libelle;
        }

        /**
         * Le titre auquel la personne écrit : déduit de sa session, jamais saisi — le laisser au client permettrait à
         * un proche de signer comme l'équipe soignante.
         */
        public static RoleAuteur de(ContexteAutorisation contexte) {
            if (contexte.possede(Role.ROLE_TS_USAGER)) {
                return USAGER;
            }
            if (contexte.possede(Role.ROLE_TS_PROCHE)) {
                return PROCHE_AIDANT;
            }
            if (contexte.possede(Role.ROLE_TS_MILIEU_VIE)) {
                return PERSONNEL_MILIEU_VIE;
            }
            return INTERVENANT;
        }

        /** L'usager et son proche : ceux que la messagerie avec l'usager concerne (addenda no 1, réponse 35). */
        public boolean estLUsagerOuSonProche() {
            return this == USAGER || this == PROCHE_AIDANT;
        }
    }

    public Message {
        if (usager == null || etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.communication.message-porte-toujours-usager-etablissement",
                    "Un message porte toujours son usager et son établissement.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.communication.auteur-message-doit-etre-identifie",
                    "L'auteur du message doit être identifié.");
        }
        if (roleAuteur == null) {
            throw new RegleMetierViolee("refus.domaine.communication.role-auteur-obligatoire",
                    "Le rôle de l'auteur est obligatoire.");
        }
        if (contenu == null || contenu.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.communication.message-vide-envoie",
                    "Un message vide ne s'envoie pas.");
        }
        if (contenu.length() > LONGUEUR_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.communication.message-peut-depasser-caracteres",
                    "Un message ne peut pas dépasser {{longueurMaximale}} caractères.",
                    ParametreDeRefus.texte("longueurMaximale", String.valueOf(LONGUEUR_MAXIMALE)));
        }
        if (envoyeA == null) {
            throw new RegleMetierViolee("refus.domaine.communication.horodatage-envoi-obligatoire",
                    "L'horodatage d'envoi est obligatoire.");
        }
    }

    public static Message envoyer(IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                                  String auteur, RoleAuteur role, String contenu, Instant maintenant) {
        return new Message(UUID.randomUUID(), usager, etablissement, auteur, role, contenu.trim(),
                maintenant, null);
    }

    /** Marque la lecture. Produit un nouveau message : l'original demeure intact. */
    public Message marquerLu(Instant maintenant) {
        return luA != null ? this
                : new Message(identifiant, usager, etablissement, auteur, roleAuteur, contenu,
                        envoyeA, maintenant);
    }

    public boolean estLu() {
        return luA != null;
    }

    /**
     * Ce lecteur lit-il ce message de l'autre côté du fil ? (US-633)
     *
     * <p>Le drapeau « lu » est unique : il dit que <strong>l'autre côté</strong> a lu — l'équipe pour un message de
     * l'usager ou de son proche, l'usager ou son proche pour un message de l'équipe. Laisser une collègue, ou l'auteur
     * lui-même, lever ce drapeau effaçait la pastille de l'usager sans qu'il ait rien lu, et lui montrait un accusé de
     * lecture que personne de l'équipe n'avait donné.
     */
    public boolean seLitDuCoteDe(RoleAuteur lecteur) {
        return roleAuteur.estLUsagerOuSonProche() != lecteur.estLUsagerOuSonProche();
    }
}
