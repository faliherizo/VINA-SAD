package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.identite.JournalDesAuthentifications;
import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotFederationsCitoyennes;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsALIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.identite.FederationCitoyenne;
import ca.vinaitsolution.telesoin.domain.identite.GarantieDIdentiteInsuffisante;
import ca.vinaitsolution.telesoin.domain.identite.GenerateurDEtat;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteAttestee;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteNumeriqueDejaLiee;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteNumeriqueNonOfferte;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonALIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.identite.ProtocoleDeFederation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.usager.ActivationRefusee;
import ca.vinaitsolution.telesoin.domain.usager.AleaDesInvitations;
import ca.vinaitsolution.telesoin.domain.usager.CodeDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.EmpreinteDeSecret;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantDeConnexionAttribue;
import ca.vinaitsolution.telesoin.domain.usager.InvitationAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.PreuveDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.Optional;
import java.util.Set;

/**
 * L'activation du compte du portail avec l'identité numérique citoyenne (US-649, ADR-0264), en cible le SQIN, simulé en
 * démonstration : la seule voie par laquelle une identité gouvernementale se lie à un compte.
 *
 * <p><strong>Deux temps, et la liaison au second seulement.</strong> D'abord la personne prouve l'invitation, comme à
 * l'activation par mot de passe ({@link PreuveDeLInvitation}) : lien, code de remise, date de naissance; rien n'est
 * consommé, et un essai faux compte. Puis elle s'authentifie chez le fournisseur citoyen de l'établissement de
 * l'invitation; au retour, si le jeton est recevable, que sa garantie atteint le minimum de l'établissement et que
 * l'identité n'ouvre encore aucun compte, l'invitation est consommée, le compte ouvert — ou repris s'il existe
 * (US-645) — et l'identité ({@code iss} + {@code sub}) liée, en un seul tout. Jamais à la volée à la connexion, jamais
 * par un attribut transmis (option C écartée, ADR-0244).
 *
 * <p>Le compte ouvert reçoit un mot de passe tiré de l'aléa et jamais montré : la personne se connecte par son identité
 * numérique; une invitation réémise (« mot de passe oublié », US-645) lui en fera choisir un si elle le souhaite.
 */
public class ActiverParIdentiteNumerique {

    /** La voie consignée au journal des authentifications : 32 caractères au plus (colonne {@code voie}). */
    static final String VOIE = "activation-identite-numerique";

    /**
     * Octets du mot de passe que nul ne connaît : 48, soit 64 caractères en base 64 — sous la borne de 72 octets du
     * hachage BCrypt, au-delà de laquelle l'empreinte est refusée.
     */
    static final int OCTETS_DU_MOT_DE_PASSE = 48;

    private final Sources sources;
    private final Federation federation;
    private final Regles regles;
    private final PreuveDeLInvitation preuves;
    private final IdentifiantsLibres identifiants;

    /** Ce que l'activation lit. */
    public record Sources(DepotInvitationsAuPortailDeLUsager invitations, DepotUsagers usagers, DepotComptes comptes) {
    }

    /** Le fournisseur citoyen de chaque établissement, son protocole, l'aléa des demandes et les liaisons. */
    public record Federation(DepotFederationsCitoyennes federations, ProtocoleDeFederation protocole,
                             GenerateurDEtat generateur, DepotLiaisonsALIdentiteNumerique liaisons) {
    }

    /** Ce qui la décide et l'écrit, comme pour l'activation par mot de passe. */
    public record Regles(OuvrirLeCompteInvite ouverture, ReprendreLeCompteParLInvitation reprise,
                         SecondFacteurDeLUsager secondFacteur, AleaDesInvitations alea, UniteDeLActivation unite,
                         JournalDesAuthentifications journal, Clock horloge) {
    }

    /** Ce que la personne saisit : le jeton du lien, le code de remise, sa date de naissance. */
    public record Preuve(String jeton, String code, LocalDate dateDeNaissance) {

        /** Masqué : ni jeton ni code dans un journal ou une trace d'exception. */
        @Override
        public String toString() {
            return "Preuve[masquée]";
        }
    }

    /**
     * L'activation suspendue le temps de l'aller-retour chez le fournisseur, retenue côté serveur : l'empreinte du jeton
     * — jamais le jeton, ni le code — et la demande de fédération (état, nonce, vérificateur PKCE).
     */
    public record EnCours(EmpreinteDeSecret jeton, DemandeDeFederation demande) {
    }

    /** Où envoyer la personne, et ce qu'il faut retenir jusqu'au retour. */
    public record Depart(String adresse, EnCours enCours) {
    }

    /** Le compte ouvert ou repris, désormais lié à l'identité numérique. */
    public record CompteLie(String identifiant, IdentifiantEtablissement etablissement, NatureDInvitation nature) {
    }

    public ActiverParIdentiteNumerique(Sources sources, Federation federation, Regles regles) {
        this.sources = sources;
        this.federation = federation;
        this.regles = regles;
        this.preuves = new PreuveDeLInvitation(sources.invitations(), sources.usagers(), regles.journal(),
                regles.horloge());
        this.identifiants = new IdentifiantsLibres(sources.comptes(), regles.alea());
    }

    /**
     * Vérifie la preuve de l'invitation, sans la consommer, puis prépare l'aller-retour chez le fournisseur citoyen de
     * son établissement.
     *
     * @throws ActivationRefusee           pour toute preuve refusée, toujours la même
     * @throws IdentiteNumeriqueNonOfferte si l'établissement de l'invitation n'offre pas l'identité numérique
     */
    public Depart commencer(Preuve preuve) {
        EmpreinteDeSecret jeton = EmpreinteDeSecret.de(preuve.jeton() == null ? "" : preuve.jeton().strip());
        PreuveDeRemise remise = new PreuveDeRemise(CodeDeRemise.saisi(preuve.code()), preuve.dateDeNaissance());
        IdentifiantEtablissement etablissement = regles.unite().executer(() -> preuves.verifier(jeton, remise, VOIE)
                .map(verifiee -> verifiee.invitation().etablissement())).orElseThrow(ActivationRefusee::new);
        FederationCitoyenne offerte = offerte(etablissement);
        DemandeDeFederation demande = new DemandeDeFederation(etablissement, federation.generateur().etat(),
                federation.generateur().etat(), federation.generateur().etat(), DemandeDeFederation.Invite.CONNEXION,
                regles.horloge().instant(), null);
        try {
            return new Depart(federation.protocole().adresseDAutorisation(offerte.fournisseur(), demande),
                    new EnCours(jeton, demande));
        } catch (AttestationRefusee injoignable) {
            regles.journal().refus(etablissement, "fournisseur-citoyen", VOIE + " : départ impossible : "
                    + injoignable.motif());
            throw new AccesRefuse("refus.application.usager.identite-numerique-injoignable",
                    "Le service d'identité numérique est injoignable pour le moment. Réessayez plus tard, ou activez "
                    + "votre compte en choisissant un mot de passe.");
        }
    }

    /**
     * Retour du fournisseur : l'identité attestée est liée au compte que l'invitation ouvre ou reprend.
     *
     * <p>L'activation en cours vient de la session côté serveur, jamais de la requête.
     *
     * @throws GarantieDIdentiteInsuffisante si le niveau attesté n'atteint pas le minimum de l'établissement
     * @throws IdentiteNumeriqueDejaLiee     si l'identité ouvre déjà un compte de l'établissement, ou ce compte une autre
     * @throws AccesRefuse                   pour un retour falsifié, échu, ou un jeton refusé
     */
    public CompteLie achever(String code, String etatRecu, EnCours enCours) {
        Instant maintenant = regles.horloge().instant();
        DemandeDeFederation demande = demandeValable(code, etatRecu, enCours, maintenant);
        IdentifiantEtablissement etablissement = demande.etablissement();
        FederationCitoyenne offerte = offerte(etablissement);
        IdentiteAttestee identite = attester(offerte, demande, code);
        if (!offerte.garantieSuffisante(identite)) {
            regles.journal().refus(etablissement, "fournisseur-citoyen", VOIE + " : garantie insuffisante");
            throw new GarantieDIdentiteInsuffisante();
        }
        if (federation.liaisons().duSujet(etablissement, identite.sujet()).isPresent()) {
            regles.journal().refus(etablissement, "fournisseur-citoyen", VOIE + " : identité déjà liée");
            throw new IdentiteNumeriqueDejaLiee();
        }
        return regles.unite().executer(() -> lier(enCours.jeton(), identite, etablissement, maintenant))
                .orElseThrow(ActivationRefusee::new);
    }

    private DemandeDeFederation demandeValable(String code, String etatRecu, EnCours enCours, Instant maintenant) {
        DemandeDeFederation demande = enCours == null ? null : enCours.demande();
        if (demande == null || !demande.estValableA(maintenant) || !demande.concordeAvec(etatRecu) || code == null
                || code.isBlank()) {
            // Sans cette liaison, un tiers ferait aboutir chez nous une autorisation obtenue ailleurs.
            regles.journal().compteInconnu("fournisseur-citoyen", VOIE + " : retour absent, échu ou état discordant");
            throw refusDuFournisseur();
        }
        return demande;
    }

    private IdentiteAttestee attester(FederationCitoyenne offerte, DemandeDeFederation demande, String code) {
        try {
            return federation.protocole().attester(offerte.fournisseur(), demande, code);
        } catch (AttestationRefusee refusee) {
            regles.journal().refus(demande.etablissement(), "fournisseur-citoyen",
                    VOIE + " : jeton refusé : " + refusee.motif());
            throw refusDuFournisseur();
        }
    }

    private Optional<CompteLie> lier(EmpreinteDeSecret jeton, IdentiteAttestee identite,
                                     IdentifiantEtablissement etablissement, Instant maintenant) {
        Optional<InvitationAuPortailDeLUsager> active = sources.invitations().verrouilleePourLActivation(jeton)
                .filter(invitation -> invitation.etatA(maintenant) == EtatDeLInvitation.ACTIVE);
        if (active.isEmpty()) {
            regles.journal().refus(etablissement, "fournisseur-citoyen", VOIE + " : invitation close au retour");
            return Optional.empty();
        }
        InvitationAuPortailDeLUsager invitation = active.get();
        Optional<String> compte = compteDeLInvitation(invitation, identite, maintenant);
        compte.ifPresent(lie -> {
            federation.liaisons().lier(new LiaisonALIdentiteNumerique(etablissement, identite.sujet(), lie,
                    maintenant));
            regles.journal().reussite(etablissement, lie, VOIE);
        });
        return compte.map(lie -> new CompteLie(lie, etablissement, invitation.nature()));
    }

    /** Le compte de la fiche, repris s'il existe déjà (US-645), sinon ouvert. */
    private Optional<String> compteDeLInvitation(InvitationAuPortailDeLUsager invitation, IdentiteAttestee identite,
                                                 Instant maintenant) {
        Optional<CompteUtilisateur> existant = invitation.nature() == NatureDInvitation.USAGER
                ? regles.reprise().compteDeLaFiche(invitation) : Optional.empty();
        if (existant.isPresent()) {
            return reprendre(invitation, existant.get(), identite, maintenant);
        }
        Usager fiche = sources.usagers().parIdentifiant(ContexteAutorisation.systeme(invitation.etablissement()),
                invitation.usager()).orElseThrow(ActivationRefusee::new);
        return Optional.of(ouvrir(invitation, ActiverLeCompteDuPortail.nomAffiche(invitation, fiche)));
    }

    /** Le compte existe : il garde son identifiant et son mot de passe, et reçoit la liaison. Suspendu, il est refusé. */
    private Optional<String> reprendre(InvitationAuPortailDeLUsager invitation, CompteUtilisateur compte,
                                       IdentiteAttestee identite, Instant maintenant) {
        if (!compte.estActif()) {
            regles.journal().refus(invitation.etablissement(), "invitation " + invitation.identifiant(),
                    VOIE + " : compte de l'usager suspendu");
            return Optional.empty();
        }
        if (federation.liaisons().duCompte(invitation.etablissement(), identite.sujet().emetteur(),
                compte.identifiant()).isPresent()) {
            throw new IdentiteNumeriqueDejaLiee();
        }
        invitation.consommerPourLeCompteRepris(maintenant, compte.identifiant(), imposeParLesRegles(invitation));
        sources.invitations().enregistrer(invitation);
        return Optional.of(compte.identifiant());
    }

    private String ouvrir(InvitationAuPortailDeLUsager invitation, String nom) {
        IdentifiantDeConnexionAttribue identifiant = identifiants.tirer();
        ContexteAutorisation compte = new ContexteAutorisation(identifiant.valeur(), invitation.etablissement(),
                Set.of(), Set.of(OuvrirLeCompteInvite.roleDe(invitation.nature())));
        regles.ouverture().ouvrir(compte, invitation.usager(), new OuvrirLeCompteInvite.Ouverture(invitation, nom,
                motDePasseInconnaissable(), imposeParLesRegles(invitation)));
        return identifiant.valeur();
    }

    /** Tiré de l'aléa, haché aussitôt et jamais montré : nul ne le connaît, la personne non plus. */
    private String motDePasseInconnaissable() {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(regles.alea().octets(OCTETS_DU_MOT_DE_PASSE));
    }

    private boolean imposeParLesRegles(InvitationAuPortailDeLUsager invitation) {
        return invitation.origine().imposeLeSecondFacteur()
                || regles.secondFacteur().impose(invitation.etablissement());
    }

    private FederationCitoyenne offerte(IdentifiantEtablissement etablissement) {
        return federation.federations().de(etablissement).filter(FederationCitoyenne::active)
                .orElseThrow(IdentiteNumeriqueNonOfferte::new);
    }

    private static AccesRefuse refusDuFournisseur() {
        return new AccesRefuse("refus.application.usager.identite-numerique-non-confirmee",
                "Le service d'identité numérique n'a pas confirmé votre identité. Reprenez l'activation depuis le lien "
                + "reçu.");
    }
}
