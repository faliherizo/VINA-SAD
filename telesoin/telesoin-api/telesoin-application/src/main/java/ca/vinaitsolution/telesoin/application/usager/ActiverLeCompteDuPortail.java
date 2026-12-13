package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.identite.JournalDesAuthentifications;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.usager.ActivationRefusee;
import ca.vinaitsolution.telesoin.domain.usager.AleaDesInvitations;
import ca.vinaitsolution.telesoin.domain.usager.AucunIdentifiantLibre;
import ca.vinaitsolution.telesoin.domain.usager.CodeDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.EmpreinteDeSecret;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantDeConnexionAttribue;
import ca.vinaitsolution.telesoin.domain.usager.InvitationAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.PreuveDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.ProcheInvite;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * L'activation d'une invitation au portail par l'usager ou son proche (US-643, ADR-0244), sans session : le lien, le
 * code de remise et la date de naissance de la fiche ouvrent le compte, ou rien.
 *
 * <p>Tout refus est le même ({@link ActivationRefusee}) : lien inconnu, échu, révoqué ou déjà utilisé, code ou date
 * faux. Un essai faux sur une invitation active est compté et écrit même refusé; le cinquième la révoque. Réussie,
 * l'activation attribue un identifiant de connexion non nominatif et ouvre le compte dans l'établissement de
 * l'invitation ({@link OuvrirLeCompteInvite}), en un seul tout ({@link UniteDeLActivation}). Le second facteur y est
 * imposé si l'établissement le veut, ou si l'invitation vient d'une demande de l'usager, faute de code remis en
 * personne; sinon il est proposé.
 *
 * <p>Une invitation de l'usager réémise alors qu'il a déjà son compte (US-645) ne l'ouvre pas une seconde fois : elle
 * en remplace le mot de passe ({@link ReprendreLeCompteParLInvitation}), sous le même identifiant. Si ce compte est
 * suspendu, l'activation est refusée comme les autres, sans compter d'essai faux.
 *
 * <p>L'invitation est lue verrouillée dans l'unité
 * ({@link DepotInvitationsAuPortailDeLUsager#verrouilleePourLActivation}) : deux activations simultanées du même lien
 * se suivent, la seconde est refusée comme les autres, et aucun essai faux compté ne se perd.
 */
public class ActiverLeCompteDuPortail {

    /** La voie consignée au registre des tentatives et au journal des authentifications. */
    static final String VOIE = "activation";

    /** Tirages d'un identifiant libre avant d'abandonner : à 50 bits, un seul suffit toujours. */
    static final int TIRAGES = 3;

    /** Empreinte comparée quand le jeton est inconnu : le code est vérifié comme s'il y avait une invitation. */
    private static final EmpreinteDeSecret LEURRE = EmpreinteDeSecret.de("activation:leurre");

    private final Sources sources;
    private final Regles regles;

    /** Ce que l'activation lit. */
    public record Sources(DepotInvitationsAuPortailDeLUsager invitations, DepotUsagers usagers, DepotComptes comptes) {
    }

    /** Ce qui la décide et l'écrit. */
    public record Regles(OuvrirLeCompteInvite ouverture, ReprendreLeCompteParLInvitation reprise,
                         SecondFacteurDeLUsager secondFacteur, AleaDesInvitations alea, UniteDeLActivation unite,
                         JournalDesAuthentifications journal, Clock horloge) {
    }

    /** Ce que la personne saisit : le jeton du lien, le code de remise, sa date de naissance, son mot de passe. */
    public record Demande(String jeton, String code, LocalDate dateDeNaissance, String motDePasse) {

        /** Masqué : ni jeton, ni code, ni mot de passe dans un journal ou une trace d'exception. */
        @Override
        public String toString() {
            return "Demande[masquée]";
        }
    }

    /**
     * Le compte ouvert ou repris : son identifiant, à montrer, sa nature, si le second facteur est imposé, et s'il est
     * déjà inscrit — un compte repris (US-645) garde le sien, rien n'est à enrôler.
     */
    public record CompteActive(String identifiant, NatureDInvitation nature, boolean secondFacteurImpose,
                               boolean secondFacteurInscrit) {
    }

    public ActiverLeCompteDuPortail(Sources sources, Regles regles) {
        this.sources = sources;
        this.regles = regles;
    }

    /** @throws ActivationRefusee pour toute preuve refusée, toujours la même */
    public CompteActive activer(Demande demande) {
        EmpreinteDeSecret jeton = EmpreinteDeSecret.de(demande.jeton() == null ? "" : demande.jeton().strip());
        PreuveDeRemise preuve = new PreuveDeRemise(CodeDeRemise.saisi(demande.code()), demande.dateDeNaissance());
        return regles.unite().executer(() -> tenter(jeton, preuve, demande.motDePasse()))
                .orElseThrow(ActivationRefusee::new);
    }

    private Optional<CompteActive> tenter(EmpreinteDeSecret jeton, PreuveDeRemise preuve, String motDePasse) {
        Optional<InvitationAuPortailDeLUsager> trouvee = sources.invitations().verrouilleePourLActivation(jeton);
        if (trouvee.isEmpty()) {
            preuve.code().correspondA(LEURRE, new UUID(0, 0));
            regles.journal().compteInconnu(jeton.hexadecimal(), VOIE);
            return Optional.empty();
        }
        InvitationAuPortailDeLUsager invitation = trouvee.get();
        Optional<Usager> fiche = sources.usagers().parIdentifiant(
                ContexteAutorisation.systeme(invitation.etablissement()), invitation.usager());
        boolean acceptee = invitation.tenterLActivation(preuve, fiche.map(Usager::dateDeNaissance).orElse(null),
                regles.horloge().instant());
        if (!acceptee) {
            sources.invitations().enregistrer(invitation);
            regles.journal().refus(invitation.etablissement(), "invitation " + invitation.identifiant(),
                    VOIE + " : preuve refusée ou invitation close");
            return Optional.empty();
        }
        String nom = nomAffiche(invitation, fiche.orElseThrow());
        Optional<CompteUtilisateur> existant = invitation.nature() == NatureDInvitation.USAGER
                ? regles.reprise().compteDeLaFiche(invitation) : Optional.empty();
        if (existant.isEmpty()) {
            return Optional.of(ouvrir(invitation, nom, motDePasse));
        }
        if (!existant.get().estActif()) {
            regles.journal().refus(invitation.etablissement(), "invitation " + invitation.identifiant(),
                    VOIE + " : compte de l'usager suspendu");
            return Optional.empty();
        }
        return Optional.of(reprendre(invitation, existant.get(), nom, motDePasse));
    }

    private CompteActive reprendre(InvitationAuPortailDeLUsager invitation, CompteUtilisateur compte, String nom,
                                   String motDePasse) {
        ContexteAutorisation titulaire = new ContexteAutorisation(compte.identifiant(), invitation.etablissement(),
                Set.of(), compte.roles());
        ReprendreLeCompteParLInvitation.Reprise reprise = regles.reprise().reprendre(titulaire, invitation.usager(),
                new OuvrirLeCompteInvite.Ouverture(invitation, nom, motDePasse, false), imposeParLesRegles(invitation));
        regles.journal().reussite(invitation.etablissement(), compte.identifiant(), VOIE);
        return new CompteActive(compte.identifiant(), invitation.nature(), reprise.secondFacteurImpose(),
                reprise.secondFacteurInscrit());
    }

    private boolean imposeParLesRegles(InvitationAuPortailDeLUsager invitation) {
        return invitation.origine().imposeLeSecondFacteur()
                || regles.secondFacteur().impose(invitation.etablissement());
    }

    private CompteActive ouvrir(InvitationAuPortailDeLUsager invitation, String nom, String motDePasse) {
        IdentifiantDeConnexionAttribue identifiant = identifiantLibre();
        boolean impose = imposeParLesRegles(invitation);
        ContexteAutorisation compte = new ContexteAutorisation(identifiant.valeur(), invitation.etablissement(),
                Set.of(), Set.of(OuvrirLeCompteInvite.roleDe(invitation.nature())));
        regles.ouverture().ouvrir(compte, invitation.usager(),
                new OuvrirLeCompteInvite.Ouverture(invitation, nom, motDePasse, impose));
        regles.journal().reussite(invitation.etablissement(), identifiant.valeur(), VOIE);
        return new CompteActive(identifiant.valeur(), invitation.nature(), impose, false);
    }

    /** Le proche est nommé par l'invitation; l'usager, par sa fiche, prénom d'abord, comme il se présente. */
    private static String nomAffiche(InvitationAuPortailDeLUsager invitation, Usager fiche) {
        return invitation.proche().map(ProcheInvite::nom).orElseGet(() -> fiche.prenom() + " " + fiche.nom());
    }

    private IdentifiantDeConnexionAttribue identifiantLibre() {
        for (int tirage = 0; tirage < TIRAGES; tirage++) {
            IdentifiantDeConnexionAttribue identifiant = IdentifiantDeConnexionAttribue.tirer(regles.alea());
            if (!sources.comptes().identifiantDeConnexionPris(identifiant.valeur())) {
                return identifiant;
            }
        }
        throw new AucunIdentifiantLibre();
    }
}
