package ca.vinaitsolution.telesoin.application.bdd.identite;

import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.personnel;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai;
import ca.vinaitsolution.telesoin.application.identite.JournalDesAuthentifications;
import ca.vinaitsolution.telesoin.application.identite.OuvrirUneSession;
import ca.vinaitsolution.telesoin.application.identite.ReglesDeConnexion;
import ca.vinaitsolution.telesoin.application.identite.SeConnecterParIdentiteNumerique;
import ca.vinaitsolution.telesoin.application.usager.ActiverParIdentiteNumerique;
import ca.vinaitsolution.telesoin.application.usager.CommandeDeRemise;
import ca.vinaitsolution.telesoin.application.usager.InviterAuPortail;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement.Nature;
import ca.vinaitsolution.telesoin.domain.identite.AccesLocalAutorise;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotAccesLocaux;
import ca.vinaitsolution.telesoin.domain.identite.EchelleDeGarantie;
import ca.vinaitsolution.telesoin.domain.identite.FederationCitoyenne;
import ca.vinaitsolution.telesoin.domain.identite.GarantieDIdentiteInsuffisante;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteAttestee;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteNumeriqueDejaLiee;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteNumeriqueNonLiee;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteNumeriqueNonOfferte;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonALIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.identite.PolitiqueDAuthentification;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.identite.SujetInstitutionnel;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLInvitation;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Étapes de « Identité numérique gouvernementale en option » (US-649; ADR-0264; CE-01 à CE-07).
 *
 * <p>Le fournisseur citoyen est la doublure en mémoire : le code d'autorisation reçu au retour désigne l'identité
 * qu'il atteste (sujet et niveau {@code acr}). Le royaume Keycloak simulé est éprouvé à part, sur base réelle, par
 * {@code IdentiteNumeriqueSurKeycloakTest}.
 */
public class EtapesDeLIdentiteNumerique {

    private static final String EMETTEUR = "https://id.exemple/realms/citoyen";
    private static final LocalDate NAISSANCE = LocalDate.of(1948, 5, 31);

    private final PortailDeLUsagerDEssai banc = new PortailDeLUsagerDEssai();
    private final DepotsEnMemoire.Etablissements etablissements = new DepotsEnMemoire.Etablissements();
    private final SeConnecterParIdentiteNumerique seConnecter;
    private final AtomicInteger codes = new AtomicInteger();
    private InviterAuPortail.InvitationRemise invitation;
    private ActiverParIdentiteNumerique.CompteLie lie;
    private SeConnecterParIdentiteNumerique.Achevement connexion;
    private Throwable refus;

    public EtapesDeLIdentiteNumerique() {
        etablissements.enregistrer(Etablissement.inscrire(ICI, "Capitale-Nationale", "essai", PortailDeLUsagerDEssai.DEBUT));
        OuvrirUneSession.Encadrement encadrement = new OuvrirUneSession.Encadrement(
                new ReglesDeConnexion(etablissement -> PolitiqueDAuthentification.PAR_DEFAUT, AUCUN_ACCES_LOCAL, false),
                JOURNAL_MUET, banc.horloge);
        AtomicInteger tirages = new AtomicInteger();
        seConnecter = new SeConnecterParIdentiteNumerique(new SeConnecterParIdentiteNumerique.Federation(
                banc.identiteNumerique, banc.identiteNumerique.fournisseur(),
                () -> "connexion-%040d".formatted(tirages.incrementAndGet()), banc.identiteNumerique),
                banc.comptes, new OuvrirUneSession(banc.facteurs, (secret, pas) -> "C" + pas, banc.comptes,
                etablissements, PortailDeLUsagerDEssai.EMPREINTES, encadrement), encadrement);
    }

    private void offrir(boolean active) {
        banc.identiteNumerique.enregistrer(FederationCitoyenne.declarer(new FederationCitoyenne.Declaration(ICI,
                        "Identité numérique (simulée)", URI.create(EMETTEUR), "telesoin",
                        new ReferenceDeSecret("env:OIDC_CITOYEN"), List.of(), null, active),
                new EchelleDeGarantie(List.of("loa1", "loa2", "loa3")), "loa2", "exploitant", banc.maintenant.get()));
    }

    /** Le code d'autorisation que le fournisseur simulé rend pour cette identité. */
    private String attester(String sujet, String garantie) {
        String code = "code-" + codes.incrementAndGet();
        banc.identiteNumerique.attestations.put(code, new IdentiteAttestee(sujet,
                new SujetInstitutionnel(EMETTEUR, sujet), banc.maintenant.get(), false, null, garantie));
        return code;
    }

    private String jeton() {
        return invitation.lienDActivation().substring(InviterAuPortail.ADRESSE_D_ACTIVATION.length());
    }

    private ActiverParIdentiteNumerique.Depart partir() {
        return banc.activerParIdentiteNumerique.commencer(new ActiverParIdentiteNumerique.Preuve(jeton(),
                invitation.codeDeRemise(), NAISSANCE));
    }

    private EtatDeLInvitation etatDeLInvitation() {
        return banc.invitations.contenu.get(0).etatA(banc.maintenant.get());
    }

    @Etantdonné("la Capitale-Nationale qui offre l'identité numérique avec le minimum {string}")
    public void offerte(String minimum) {
        assertThat(minimum).isEqualTo("loa2");
        offrir(true);
    }

    @Etantdonné("la Capitale-Nationale qui n'offre plus l'identité numérique")
    public void desactivee() {
        offrir(false);
    }

    @Etantdonné("Rita invitée au portail")
    public void invitee() {
        banc.declarerLePortail(banc.rita, Nature.ACCORD);
        invitation = banc.inviter.inviterLUsager(personnel(Role.ROLE_TS_INTERVENANT), banc.rita,
                CommandeDeRemise.EN_PERSONNE);
    }

    @Etantdonné("l'identité {string} déjà liée à un autre compte de l'établissement")
    public void dejaLiee(String sujet) {
        banc.identiteNumerique.lier(new LiaisonALIdentiteNumerique(ICI, new SujetInstitutionnel(EMETTEUR, sujet),
                "autre-compte", banc.maintenant.get()));
    }

    @Etantdonné("Rita qui a activé son compte avec l'identité {string} attestée {string}")
    @Quand("Rita active son compte avec l'identité {string} attestée {string}")
    public void activer(String sujet, String garantie) {
        try {
            ActiverParIdentiteNumerique.Depart depart = partir();
            lie = banc.activerParIdentiteNumerique.achever(attester(sujet, garantie),
                    depart.enCours().demande().etat(), depart.enCours());
        } catch (RuntimeException refusee) {
            refus = refusee;
        }
    }

    @Quand("Rita choisit d'activer son compte avec l'identité numérique")
    public void choisir() {
        try {
            partir();
        } catch (RuntimeException refusee) {
            refus = refusee;
        }
    }

    @Quand("l'identité {string} attestée {string} se connecte")
    public void seConnecter(String sujet, String garantie) {
        try {
            DemandeDeFederation demande = seConnecter.commencer(ICI.code()).demande();
            connexion = seConnecter.achever(attester(sujet, garantie), demande.etat(), demande);
        } catch (RuntimeException refusee) {
            refus = refusee;
        }
    }

    @Alors("le compte de Rita est lié à l'identité {string}")
    public void lieA(String sujet) {
        assertThat(refus).isNull();
        assertThat(banc.identiteNumerique.duSujet(ICI, new SujetInstitutionnel(EMETTEUR, sujet)))
                .map(LiaisonALIdentiteNumerique::compte).contains(lie.identifiant());
        assertThat(banc.comptes.parIdentifiantDeConnexion(lie.identifiant()).orElseThrow().identifiantMetier())
                .isEqualTo(banc.rita.toString());
    }

    @Alors("l'invitation de Rita est consommée")
    public void consommee() {
        assertThat(etatDeLInvitation()).isEqualTo(EtatDeLInvitation.CONSOMMEE);
    }

    @Alors("l'invitation de Rita reste active")
    public void resteActive() {
        assertThat(etatDeLInvitation()).isEqualTo(EtatDeLInvitation.ACTIVE);
    }

    @Alors("une session d'usager est ouverte sans second facteur")
    public void sessionOuverte() {
        assertThat(refus).isNull();
        assertThat(connexion.etape().secondFacteurExige()).isFalse();
        assertThat(connexion.etape().session().roles()).containsExactly("ROLE_TS_USAGER");
        assertThat(connexion.etape().identifiantCompte()).isEqualTo(lie.identifiant());
    }

    @Alors("la connexion est refusée : identité non liée")
    public void nonLiee() {
        assertThat(refus).isInstanceOf(IdentiteNumeriqueNonLiee.class);
    }

    @Alors("la connexion est refusée : garantie insuffisante")
    @Alors("l'activation est refusée : garantie insuffisante")
    public void garantieInsuffisante() {
        assertThat(refus).isInstanceOf(GarantieDIdentiteInsuffisante.class);
    }

    @Alors("l'activation est refusée : identité déjà liée")
    public void identiteDejaLiee() {
        assertThat(refus).isInstanceOf(IdentiteNumeriqueDejaLiee.class);
    }

    @Alors("l'activation est refusée : identité numérique non offerte")
    public void nonOfferte() {
        assertThat(refus).isInstanceOf(IdentiteNumeriqueNonOfferte.class);
    }

    @Alors("aucun compte n'est ouvert")
    public void aucunCompte() {
        assertThat(banc.comptes.parIdentifiantDeConnexion("sub-inconnu")).isEmpty();
        assertThat(banc.invitations.contenu.get(0).activation().compteOuvert()).isNull();
        assertThat(banc.identiteNumerique.liaisons()).isEmpty();
    }

    @Alors("aucune identité n'est liée")
    public void aucuneLiaison() {
        assertThat(banc.identiteNumerique.liaisons()).isEmpty();
    }

    /** Aucun établissement n'a d'accès local : la connexion citoyenne n'en dépend pas. */
    private static final DepotAccesLocaux AUCUN_ACCES_LOCAL = new DepotAccesLocaux() {
        @Override
        public Optional<AccesLocalAutorise> de(IdentifiantEtablissement etablissement, String compte) {
            return Optional.empty();
        }

        @Override
        public List<AccesLocalAutorise> deLEtablissement(IdentifiantEtablissement etablissement) {
            return List.of();
        }

        @Override
        public void enregistrer(AccesLocalAutorise acces) {
            throw new UnsupportedOperationException("aucun accès local dans ces scénarios");
        }

        @Override
        public void retirer(IdentifiantEtablissement etablissement, String compte, String retirePar,
                            Instant retireLe) {
            throw new UnsupportedOperationException("aucun accès local dans ces scénarios");
        }
    };

    /** Le journal des authentifications est éprouvé par les essais unitaires; ici il ne retient rien. */
    private static final JournalDesAuthentifications JOURNAL_MUET = new JournalDesAuthentifications() {
        @Override
        public void refus(IdentifiantEtablissement etablissement, String compte, String motif) {
            // muet : voir la javadoc du champ
        }

        @Override
        public void reussite(IdentifiantEtablissement etablissement, String compte, String voie) {
            // muet : voir la javadoc du champ
        }

        @Override
        public void compteInconnu(String identifiantSaisi, String voie, String motif) {
            // muet : voir la javadoc du champ
        }

        @Override
        public void verrouillage(IdentifiantEtablissement etablissement, String compte, String motif) {
            // muet : voir la javadoc du champ
        }

        @Override
        public void fermeture(IdentifiantEtablissement etablissement, String compte, String cause) {
            // muet : voir la javadoc du champ
        }
    };
}
