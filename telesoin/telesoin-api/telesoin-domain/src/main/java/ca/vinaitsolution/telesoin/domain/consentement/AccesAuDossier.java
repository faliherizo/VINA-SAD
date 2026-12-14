package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Qui peut voir ou alimenter le dossier d'un usager, et à quel titre.
 *
 * <p>Trois voies distinctes, et aucune autre — le refus est le comportement par défaut :
 *
 * <ol>
 *   <li>l'<strong>usager lui-même</strong>, et uniquement son propre dossier ;</li>
 *   <li>un <strong>professionnel</strong> de l'établissement, au titre de son rôle ou de sa permission ;</li>
 *   <li>un <strong>tiers</strong> — proche aidant ou personnel de RI/RPA — au titre d'un
 *       consentement actif dont la portée couvre l'action demandée.</li>
 * </ol>
 *
 * <p>Le <strong>représentant</strong> de l'usager (US-646, ADR-0263) — tuteur, mandataire, titulaire de l'autorité
 * parentale — est un tiers de la troisième voie, jamais l'usager lui-même : il agit par son propre compte de proche,
 * au titre d'un consentement de portée « représentation ». Ce consentement ne vaut que pour un compte de proche, pas
 * pour le personnel d'un milieu de vie. Deux règles bornent en amont la première voie et la représentation :
 * {@link #exigerQueLUsagerAgisseLuiMeme} (inaptitude, seuil d'âge) et {@link #exigerQueLaQualiteRepresente}
 * (autorité parentale au-delà du seuil).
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
        /**
         * Lire le dossier. Décidée par permission (FONC-T01, ADR-0007) : un rôle personnalisé qui la
         * porte vaut titre professionnel, comme les rôles de départ dont le modèle la contient.
         */
        CONSULTER("dossier-sante.dossier.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE),
        /*
         * Trois actes de soin, chacun sa permission (FONC-T01) : celle de qui agit sur le dossier
         * d'autrui. Les permissions voisines ne conviennent pas — la saisie et la messagerie sont
         * aussi celles de l'usager et de ses proches, qui agissent ici à leur propre titre
         * (identité, consentement), jamais par cette permission.
         */
        SAISIR_UNE_MESURE("telesurveillance.mesures.saisir-pour-autrui", Role.ROLE_TS_INTERVENANT),
        ECRIRE_UN_MESSAGE("communication.messages.ecrire-au-dossier", Role.ROLE_TS_INTERVENANT),
        PARTICIPER_A_UN_APPEL("communication.appels.participer", Role.ROLE_TS_INTERVENANT),
        // Lire une synthèse d'aide à l'interprétation relève de la consultation : le pilotage
        // clinique doit pouvoir juger sur pièces ce que le rédacteur produit, sinon personne
        // n'est en mesure de retirer une aide qui égare.
        LIRE_UNE_SYNTHESE("telesurveillance.interpretations.consulter", Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_PILOTAGE),
        /*
         * En demander une nouvelle, en revanche, est un acte de soin.
         *
         * Le pilotage lit et ne provoque pas : une demande sollicite un service externe, coûte,
         * et fait naître dans le dossier une pièce datée que quelqu'un devra relire. Ouvrir ce
         * geste au pilotage produirait des synthèses que personne n'a demandées pour soigner et
         * que personne ne relira.
         */
        DEMANDER_UNE_SYNTHESE("telesurveillance.interpretations.demander", Role.ROLE_TS_INTERVENANT);

        private final String permission;
        private final Role[] professionnels;

        Action(String permission, Role... professionnels) {
            this.permission = permission;
            this.professionnels = professionnels;
        }

        /**
         * Permission qui qualifie le professionnel (FONC-T01). Un test d'architecture vérifie que
         * les modèles qui la contiennent sont exactement {@link #professionnels()}.
         */
        public String permission() {
            return permission;
        }

        /** Rôles de départ qui qualifient le professionnel quand les permissions ne sont pas résolues. */
        public Set<Role> professionnels() {
            return EnumSet.copyOf(Arrays.asList(professionnels));
        }
    }

    public static void exiger(ContexteAutorisation contexte, IdentifiantUsager usager,
                              Action action, List<Consentement> consentements, Instant maintenant) {
        if (!admet(contexte, usager, action, consentements, maintenant)) {
            throw new AccesRefuse(
                    "refus.domaine.consentement.aucun-titre-permet-acces-dossier-ni-identite", "Aucun titre ne permet cet accès au dossier : ni identité de l'usager, ni rôle "
                            + "professionnel, ni consentement actif de portée suffisante.");
        }
    }

    /** Vrai si l'une des trois voies admet cette action — la même décision que {@link #exiger}, sans refus. */
    public static boolean admet(ContexteAutorisation contexte, IdentifiantUsager usager,
                                Action action, List<Consentement> consentements, Instant maintenant) {
        return estLUsagerLuiMeme(contexte, usager) || estUnProfessionnelHabilite(contexte, action)
                || estUnTiersConsenti(contexte, usager, action, consentements, maintenant);
    }

    /** L'usager n'accède qu'à son propre dossier — son identifiant de session doit correspondre. */
    private static boolean estLUsagerLuiMeme(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return contexte.possede(Role.ROLE_TS_USAGER)
                && contexte.identifiantUtilisateur().equals(usager.toString());
    }

    /**
     * Professionnel habilité à cette action dans tout l'établissement.
     *
     * <p>Une permission tenue d'un rôle limité à l'équipe ne qualifie pas ici : cette règle ne
     * connaît pas l'équipe responsable de l'usager. C'est le cas d'utilisation qui la connaît qui
     * ouvre le dossier aux seuls usagers de ses équipes (FONC-T01) — ailleurs, le refus par défaut
     * s'applique, plutôt qu'une ouverture à tout l'établissement que le rôle n'accorde pas.
     */
    private static boolean estUnProfessionnelHabilite(ContexteAutorisation contexte, Action action) {
        return contexte.possedePermission(action.permission, action.professionnels)
                && !contexte.estLimiteeALEquipe(action.permission);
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
                .filter(consentement -> !consentement.portee().representation()
                        || contexte.possede(Role.ROLE_TS_PROCHE))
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

    /**
     * La première voie — l'usager agissant lui-même, par son propre compte — n'est ouverte qu'à l'usager apte qui a
     * atteint le seuil d'âge de l'établissement (US-646, ADR-0263). C'est ce qu'exigent l'invitation de l'usager, sa
     * réémission et l'accord de sa demande d'accès. L'inaptitude l'emporte : elle se dit d'abord.
     *
     * @throws UsagerInapte          si une inaptitude est consignée à la fiche
     * @throws UsagerSousLeSeuilDAge si l'usager n'a pas atteint le seuil d'âge
     */
    public static void exigerQueLUsagerAgisseLuiMeme(SituationDeLUsager situation) {
        if (situation.inapte()) {
            throw new UsagerInapte();
        }
        if (situation.sousLeSeuil()) {
            throw new UsagerSousLeSeuilDAge(situation.seuil());
        }
    }

    /**
     * Vrai si une qualité de représentant vaut encore pour cet usager (US-646, ADR-0263) : une qualité liée à la
     * minorité — l'autorité parentale — cesse de valoir au seuil d'âge, sauf si l'établissement maintient l'accès du
     * parent au-delà (paramètre DYN-05; réponse de l'organisme attendue, Q-638b). Les autres qualités — tutelle,
     * mandat, proche aidant désigné — ne dépendent pas de l'âge.
     */
    public static boolean laQualiteRepresente(SituationDeLUsager situation, boolean qualiteLieeALaMinorite,
                                              boolean accesDuParentApresLeSeuil) {
        return !qualiteLieeALaMinorite || situation.sousLeSeuil() || accesDuParentApresLeSeuil;
    }

    /**
     * La même décision que {@link #laQualiteRepresente}, en refus.
     *
     * @throws RepresentationParentaleApresLeSeuil si la qualité ne représente plus cet usager
     */
    public static void exigerQueLaQualiteRepresente(SituationDeLUsager situation, boolean qualiteLieeALaMinorite,
                                                    boolean accesDuParentApresLeSeuil) {
        if (!laQualiteRepresente(situation, qualiteLieeALaMinorite, accesDuParentApresLeSeuil)) {
            throw new RepresentationParentaleApresLeSeuil();
        }
    }
}
