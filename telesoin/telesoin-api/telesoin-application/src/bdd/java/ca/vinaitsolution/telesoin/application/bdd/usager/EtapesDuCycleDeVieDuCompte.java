package ca.vinaitsolution.telesoin.application.bdd.usager;

import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.personnel;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DemandesDAccesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai;
import ca.vinaitsolution.telesoin.application.usager.ActiverLeCompteDuPortail;
import ca.vinaitsolution.telesoin.application.usager.CommandeDeRemise;
import ca.vinaitsolution.telesoin.application.usager.InviterAuPortail;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement.Nature;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.ModeDeVerificationDIdentite;
import ca.vinaitsolution.telesoin.domain.identite.MotifDeSuspension;
import ca.vinaitsolution.telesoin.domain.identite.QuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.identite.SuspensionDeCompte;
import ca.vinaitsolution.telesoin.domain.identite.VerificationDIdentite;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLaDemandeDAcces;
import ca.vinaitsolution.telesoin.domain.usager.InvitationAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.SuiviDeLaFiche;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Étapes de « Cycle de vie du compte de l'usager » (US-645, CE-01 à CE-07). */
public class EtapesDuCycleDeVieDuCompte {

    private static final String COMPTE = "u7kq-3mpx-9w";
    private static final String COURRIEL = "rita@exemple.invalid";

    private final DemandesDAccesDEssai demandes = new DemandesDAccesDEssai();
    private PortailDeLUsagerDEssai banc = new PortailDeLUsagerDEssai();
    private final ContexteAutorisation infirmiere = personnel(Role.ROLE_TS_INTERVENANT);
    private IdentifiantUsager rita = banc.rita;
    private UUID demande;
    private InviterAuPortail.InvitationRemise remise;
    private String motDePasse;
    private RuntimeException refus;

    private void tenter(Runnable geste) {
        refus = null;
        try {
            geste.run();
        } catch (RuntimeException exception) {
            refus = exception;
        }
    }

    private CompteUtilisateur compte() {
        return banc.comptes.parIdentifiantDeConnexion(COMPTE).orElseThrow();
    }

    private List<InvitationAuPortailDeLUsager> invitations() {
        return banc.invitations.contenu;
    }

    private EtatDeLInvitation etat(InvitationAuPortailDeLUsager invitation) {
        return invitation.etatA(banc.maintenant.get());
    }

    @Etantdonné("Rita, qui a consenti au portail")
    public void ritaConsent() {
        banc.declarerLePortail(rita, Nature.ACCORD);
    }

    @Etantdonné("une invitation active de Rita")
    public void invitationActive() {
        banc.inviter.reemettreALUsager(infirmiere, rita, CommandeDeRemise.EN_PERSONNE);
    }

    @Etantdonné("le compte de Rita")
    public void compteDeRita() {
        banc.ouvrirLeCompteDeLUsager(rita);
    }

    @Etantdonné("le compte de Rita, avec son second facteur")
    public void compteAvecSecondFacteur() {
        compteDeRita();
        banc.facteurs.actif(COMPTE);
    }

    @Etantdonné("le compte de Rita, avec son second facteur et ses questions de récupération")
    public void compteAvecQuestions() {
        compteAvecSecondFacteur();
        banc.questions.enregistrer(QuestionsDeRecuperation.definir(COMPTE, List.of(
                new QuestionsDeRecuperation.Redaction("Ma première école ?", "Saint-Roch"),
                new QuestionsDeRecuperation.Redaction("Mon premier chien ?", "Pistache"),
                new QuestionsDeRecuperation.Redaction("Ma rue d'enfance ?", "Des Érables")),
                PortailDeLUsagerDEssai.EMPREINTES));
    }

    @Etantdonné("une fiche avec compte qui porte le courriel {string}")
    public void ficheAvecCompte(String courriel) {
        banc = demandes.portail;
        rita = demandes.inscrire(ICI, "Rita", "Tremblay", courriel);
        banc.declarerLePortail(rita, Nature.ACCORD);
        banc.ouvrirLeCompteDeLUsager(rita);
    }

    @Etantdonné("le dernier épisode de Rita clos depuis {int} jours")
    public void episodeClos(int jours) {
        banc.suivis.put(rita, new SuiviDeLaFiche(false, Optional.of(new SuiviDeLaFiche.Cloture(new UUID(0xE9, 1),
                banc.maintenant.get().minus(Duration.ofDays(jours))))));
    }

    @Quand("l'infirmière réémet l'invitation de Rita")
    public void reemettre() {
        remise = banc.inviter.reemettreALUsager(infirmiere, rita, CommandeDeRemise.EN_PERSONNE);
    }

    @Quand("Rita active la nouvelle invitation avec le mot de passe {string}")
    public void activer(String nouveau) {
        motDePasse = nouveau;
        banc.activer.activer(new ActiverLeCompteDuPortail.Demande(remise.lienDActivation().substring(
                InviterAuPortail.ADRESSE_D_ACTIVATION.length()), remise.codeDeRemise(), LocalDate.of(1948, 5, 31),
                nouveau));
    }

    @Quand("l'usager demande l'accès avec ce courriel")
    public void demander() {
        demande = demandes.deposer(ICI, DemandesDAccesDEssai.saisie("Rita", "Tremblay", COURRIEL,
                LangueDeLInvitation.FRANCAIS));
    }

    @Quand("la file des demandes d'accès est examinée")
    public void examiner() {
        demandes.traiter.traiter(ICI);
    }

    @Quand("l'infirmière accepte la demande")
    public void accepter() {
        demandes.gerer.accepter(infirmiere, rita, demande);
    }

    @Quand("l'infirmière réinitialise le second facteur, pièce d'identité vérifiée en personne")
    public void reinitialiserEnPersonne() {
        banc.reinitialiser.reinitialiser(infirmiere, rita, new VerificationDIdentite(
                ModeDeVerificationDIdentite.EN_PERSONNE, true, null));
    }

    @Quand("l'infirmière réinitialise le second facteur avec les réponses {string}, {string}, {string}")
    public void reinitialiserParQuestions(String premiere, String deuxieme, String troisieme) {
        tenter(() -> banc.reinitialiser.reinitialiser(infirmiere, rita, new VerificationDIdentite(
                ModeDeVerificationDIdentite.QUESTIONS_VERIFIEES, false, List.of(premiere, deuxieme, troisieme))));
    }

    @Quand("le traitement de la fin des suivis passe")
    public void finDesSuivis() {
        banc.finDesSuivis.traiter(ICI);
    }

    @Quand("Rita est réinscrite au suivi")
    public void reinscrite() {
        banc.suivis.put(rita, new SuiviDeLaFiche(true, Optional.empty()));
    }

    @Quand("le décès de Rita est signalé")
    public void deces() {
        banc.suspendre.suspendre(ContexteAutorisation.systeme(ICI), rita, MotifDeSuspension.DECES,
                new UUID(0xDEC, 1));
    }

    @Alors("l'invitation précédente est révoquée par l'infirmière")
    public void revoqueeParLInfirmiere() {
        assertThat(etat(invitations().getFirst())).isEqualTo(EtatDeLInvitation.REVOQUEE);
        assertThat(invitations().getFirst().cycle().revoqueePar()).isEqualTo(infirmiere.identifiantUtilisateur());
    }

    @Alors("l'invitation précédente est révoquée")
    public void revoquee() {
        assertThat(etat(invitations().getFirst())).isEqualTo(EtatDeLInvitation.REVOQUEE);
    }

    @Alors("la nouvelle invitation est active")
    public void nouvelleActive() {
        assertThat(invitations()).hasSize(2);
        assertThat(etat(invitations().getLast())).isEqualTo(EtatDeLInvitation.ACTIVE);
    }

    @Alors("le compte repris est {string}, avec le nouveau mot de passe")
    public void compteRepris(String identifiant) {
        assertThat(banc.comptes.deLEtablissement(infirmiere, ICI).stream()
                .filter(compte -> compte.roles().contains(Role.ROLE_TS_USAGER))).singleElement()
                .satisfies(compte -> {
                    assertThat(compte.identifiant()).isEqualTo(identifiant);
                    assertThat(compte.empreinteMotDePasse()).isEqualTo("empreinte:" + motDePasse);
                });
    }

    @Alors("aucun lien ne part et la demande attend")
    public void attend() {
        assertThat(banc.courriels.remis).isEmpty();
        assertThat(demandes.lue(demande).suivi().etat()).isEqualTo(EtatDeLaDemandeDAcces.EN_ATTENTE);
    }

    @Alors("un lien part au courriel de la fiche")
    public void lienParti() {
        assertThat(banc.courriels.remis).singleElement()
                .satisfies(message -> assertThat(message.destinataire()).isEqualTo(COURRIEL));
        assertThat(demandes.lue(demande).suivi().etat()).isEqualTo(EtatDeLaDemandeDAcces.ACCEPTEE);
    }

    @Alors("le compte n'a plus de second facteur")
    public void sansSecondFacteur() {
        assertThat(banc.facteurs.parCompte(COMPTE)).isEmpty();
    }

    @Alors("le refus est {string}")
    public void refus(String nature) {
        assertThat(refus).isNotNull();
        assertThat(refus.getClass().getSimpleName()).isEqualTo(nature);
    }

    @Alors("le compte a toujours son second facteur")
    public void avecSecondFacteur() {
        assertThat(banc.facteurs.parCompte(COMPTE)).isPresent();
    }

    @Alors("le compte de Rita est suspendu pour {string}")
    public void suspendu(String motif) {
        assertThat(compte().estActif()).isFalse();
        assertThat(banc.suspensions.contenu).extracting(SuspensionDeCompte::motif)
                .contains(MotifDeSuspension.valueOf(motif));
    }

    @Alors("le compte de Rita est actif")
    public void actif() {
        assertThat(compte().estActif()).isTrue();
    }

    @Alors("l'infirmière ne peut plus réémettre : {string}")
    public void reemissionRefusee(String nature) {
        tenter(this::reemettre);
        refus(nature);
    }
}
