package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.List;

/**
 * Qui peut voir ou alimenter le dossier d'un usager, et à quel titre.
 *
 * <p>Trois voies distinctes, et aucune autre — le refus est le comportement par défaut :
 *
 * <ol>
 *   <li>l'<strong>usager lui-même</strong>, et uniquement son propre dossier ;</li>
 *   <li>un <strong>professionnel</strong> de l'établissement, au titre de son rôle ;</li>
 *   <li>un <strong>tiers</strong> — proche aidant ou personnel de RI/RPA — au titre d'un
 *       consentement actif dont la portée couvre l'action demandée.</li>
 * </ol>
 *
 * <p>La troisième voie est réévaluée à chaque requête à partir des consentements en base. Une
 * révocation produit donc un effet immédiat, sans attendre l'expiration d'une session ni le
 * rafraîchissement d'un cache : c'est ce qui rend tenable l'engagement pris au document 6 de la
 * réponse à l'avis.
 *
 * <p>Fonction pure du domaine : elle reçoit les consentements plutôt que d'aller les chercher, et
 * se teste donc sans base de données.
 */
public final class AccesAuDossier {

    private AccesAuDossier() {
    }

    /**
     * Ce qu'un demandeur cherche à faire du dossier.
     *
     * <p>La distinction entre lire et intervenir n'est pas décorative : <strong>le pilotage lit,
     * il ne soigne pas</strong>. Un pilote clinique consulte les dossiers pour régler les
     * protocoles et mesurer la charge de son service ; écrire à l'usager ou entrer dans son appel
     * sont des actes de soin, qui supposent une relation clinique. Confondre les deux ferait
     * apparaître dans un fil de messages, ou dans un appel vidéo au domicile, quelqu'un que
     * l'usager n'a jamais rencontré.
     */
    public enum Action {
        CONSULTER,
        SAISIR_UNE_MESURE,
        ECRIRE_UN_MESSAGE,
        PARTICIPER_A_UN_APPEL,
        LIRE_UNE_SYNTHESE,
        DEMANDER_UNE_SYNTHESE
    }

    public static void exiger(ContexteAutorisation contexte, IdentifiantUsager usager,
                              Action action, List<Consentement> consentements, Instant maintenant) {
        if (estLUsagerLuiMeme(contexte, usager) || estUnProfessionnelHabilite(contexte, action)) {
            return;
        }
        if (estUnTiersConsenti(contexte, usager, action, consentements, maintenant)) {
            return;
        }
        throw new AccesRefuse(
                "Aucun titre ne permet cet accès au dossier : ni identité de l'usager, ni rôle "
                        + "professionnel, ni consentement actif de portée suffisante.");
    }

    /** L'usager n'accède qu'à son propre dossier — son identifiant de session doit correspondre. */
    private static boolean estLUsagerLuiMeme(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return contexte.possede(Role.ROLE_TS_USAGER)
                && contexte.identifiantUtilisateur().equals(usager.toString());
    }

    private static boolean estUnProfessionnelHabilite(ContexteAutorisation contexte, Action action) {
        return switch (action) {
            case CONSULTER -> contexte.possedeUnDes(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
            // Trois actes de soin, une seule habilitation : celle de qui suit l'usager.
            case SAISIR_UNE_MESURE, ECRIRE_UN_MESSAGE, PARTICIPER_A_UN_APPEL ->
                    contexte.possede(Role.ROLE_TS_INTERVENANT);
            // Lire une synthèse d'aide à l'interprétation relève de la consultation : le pilotage
            // clinique doit pouvoir juger sur pièces ce que le rédacteur produit, sinon personne
            // n'est en mesure de retirer une aide qui égare.
            case LIRE_UNE_SYNTHESE ->
                    contexte.possedeUnDes(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
            /*
             * En demander une nouvelle, en revanche, est un acte de soin.
             *
             * Le pilotage lit et ne provoque pas : une demande sollicite un service externe, coûte,
             * et fait naître dans le dossier une pièce datée que quelqu'un devra relire. Ouvrir ce
             * geste au pilotage produirait des synthèses que personne n'a demandées pour soigner et
             * que personne ne relira.
             */
            case DEMANDER_UNE_SYNTHESE -> contexte.possede(Role.ROLE_TS_INTERVENANT);
        };
    }

    private static boolean estUnTiersConsenti(ContexteAutorisation contexte, IdentifiantUsager usager,
                                              Action action, List<Consentement> consentements,
                                              Instant maintenant) {
        if (!contexte.possedeUnDes(Role.ROLE_TS_PROCHE, Role.ROLE_TS_MILIEU_VIE)) {
            return false;
        }
        return consentements.stream()
                .filter(consentement -> consentement.usager().equals(usager))
                .filter(consentement -> consentement.beneficiaire().equals(contexte.identifiantUtilisateur()))
                .filter(consentement -> consentement.etablissement().equals(contexte.etablissement()))
                .anyMatch(consentement -> switch (action) {
                    // Écrire à l'équipe et rejoindre un appel relèvent de la consultation du
                    // dossier, non de la saisie : la portée « saisie » vise les mesures, et exiger
                    // ici priverait de parole un proche aidant que l'usager a pourtant autorisé à
                    // suivre son dossier — précisément la personne qui appelle quand il ne peut pas.
                    case CONSULTER, ECRIRE_UN_MESSAGE, PARTICIPER_A_UN_APPEL, LIRE_UNE_SYNTHESE ->
                            consentement.autoriseLaConsultationA(maintenant);
                    case SAISIR_UNE_MESURE -> consentement.autoriseLaSaisieA(maintenant);
                    // Un tiers ne provoque pas de lecture automatisée du dossier de l'usager : le
                    // consentement porte sur l'accès aux données, non sur la production de pièces
                    // cliniques nouvelles au nom de quelqu'un d'autre.
                    case DEMANDER_UNE_SYNTHESE -> false;
                });
    }
}
