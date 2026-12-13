package ca.vinaitsolution.telesoin.application.bdd.usager;

import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.personnel;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai;
import ca.vinaitsolution.telesoin.application.usager.ActiverLeCompteDuPortail;
import ca.vinaitsolution.telesoin.application.usager.CommandeDeRemise;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLePortailDeLUsager;
import ca.vinaitsolution.telesoin.application.usager.InviterAuPortail;
import ca.vinaitsolution.telesoin.application.usager.SecondFacteurImposeALActivation;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement.Nature;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.ActivationRefusee;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.InvitationAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Étapes de « Activation du compte du portail par l'usager ou son proche » (US-643, CE-01 à CE-07). */
public class EtapesDeLActivationDuCompte {

    private static final String MOT_DE_PASSE = "Un mot de passe assez long 643";

    private final PortailDeLUsagerDEssai banc = new PortailDeLUsagerDEssai();
    private final ContexteAutorisation infirmiere = personnel(Role.ROLE_TS_INTERVENANT);
    private final List<RuntimeException> refus = new ArrayList<>();
    private InviterAuPortail.InvitationRemise remise;
    private ActiverLeCompteDuPortail.CompteActive active;

    private String jeton() {
        return remise.lienDActivation().substring(InviterAuPortail.ADRESSE_D_ACTIVATION.length());
    }

    private void tenter(String jeton, String code, String naissance, String motDePasse) {
        try {
            active = banc.activer.activer(new ActiverLeCompteDuPortail.Demande(jeton, code, LocalDate.parse(naissance),
                    motDePasse));
        } catch (RuntimeException exception) {
            refus.add(exception);
        }
    }

    private InvitationAuPortailDeLUsager invitationDeRita() {
        return banc.invitations.contenu.stream().filter(invitation -> invitation.nature() == NatureDInvitation.USAGER)
                .reduce((premiere, derniere) -> derniere).orElseThrow();
    }

    private CompteUtilisateur compteOuvert() {
        return banc.comptes.parIdentifiantDeConnexion(active.identifiant()).orElseThrow();
    }

    @Etantdonné("Rita, née le {word}, qui accorde la finalité « portail »")
    public void accorder(String naissance) {
        assertThat(banc.usagers.parIdentifiant(ContexteAutorisation.systeme(PortailDeLUsagerDEssai.ICI), banc.rita)
                .orElseThrow().dateDeNaissance()).isEqualTo(LocalDate.parse(naissance));
        banc.declarerLePortail(banc.rita, Nature.ACCORD);
    }

    @Etantdonné("l'infirmière qui invite Rita au portail")
    public void inviterRita() {
        remise = banc.inviter.inviterLUsager(infirmiere, banc.rita, CommandeDeRemise.EN_PERSONNE);
    }

    @Etantdonné("l'infirmière qui invite le proche {string}")
    public void inviterUnProche(String nom) {
        remise = banc.inviter.inviterUnProche(infirmiere, banc.rita, new InviterAuPortail.CommandeProche(nom, true,
                false, true), CommandeDeRemise.EN_PERSONNE);
    }

    @Etantdonné("l'établissement qui impose le second facteur à l'usager")
    public void imposer() {
        banc.secondFacteurImpose.set(true);
    }

    @Quand("{word} active son compte avec le bon code et le {word}")
    public void activer(String qui, String naissance) {
        tenter(jeton(), remise.codeDeRemise(), naissance, MOT_DE_PASSE);
    }

    @Quand("Rita active son compte avec le code {string} et le {word}")
    public void activerAvecLeCode(String code, String naissance) {
        tenter(jeton(), code, naissance, MOT_DE_PASSE);
    }

    @Quand("Rita active son compte avec le bon code, le {word} et le mot de passe {string}")
    public void activerAvecLeMotDePasse(String naissance, String motDePasse) {
        tenter(jeton(), remise.codeDeRemise(), naissance, motDePasse);
    }

    @Quand("quelqu'un active un compte avec un jeton inconnu")
    public void jetonInconnu() {
        tenter("jeton-inconnu-643", remise.codeDeRemise(), "1948-05-31", MOT_DE_PASSE);
    }

    @Quand("Rita se trompe de code {int} fois")
    public void seTromper(int fois) {
        for (int essai = 0; essai < fois; essai++) {
            tenter(jeton(), "AAAAAAAA", "1948-05-31", MOT_DE_PASSE);
        }
    }

    @Quand("{int} heures passent avant l'activation")
    public void avancer(int heures) {
        banc.avancer(Duration.ofHours(heures));
    }

    @Alors("un compte d'usager est ouvert sous un identifiant attribué")
    public void compteDeLUsager() {
        assertThat(refus).isEmpty();
        assertThat(active.identifiant()).matches("[a-z2-9]{4}-[a-z2-9]{4}-[a-z2-9]{2}");
        assertThat(compteOuvert().roles()).containsExactly(Role.ROLE_TS_USAGER);
        assertThat(compteOuvert().identifiantMetier()).isEqualTo(banc.rita.toString());
        assertThat(compteOuvert().etablissement()).isEqualTo(PortailDeLUsagerDEssai.ICI);
    }

    @Alors("l'état de l'invitation de Rita est {string}")
    public void etat(String etat) {
        assertThat(invitationDeRita().etatA(banc.maintenant.get())).isEqualTo(EtatDeLInvitation.valueOf(etat));
    }

    @Alors("le second facteur est {string}")
    public void secondFacteur(String mode) {
        assertThat(active.secondFacteurImpose()).isEqualTo("imposé".equals(mode));
    }

    @Alors("la connexion du compte ouvert exige le second facteur")
    public void connexion() {
        assertThat(new SecondFacteurImposeALActivation(banc.invitations).imposeA(compteOuvert())).isTrue();
    }

    @Alors("les {int} refus sont identiques et ne nomment ni le code ni la date seuls")
    public void refusIdentiques(int nombre) {
        assertThat(refus).hasSize(nombre).allSatisfy(exception -> {
            assertThat(exception).isInstanceOf(ActivationRefusee.class);
            assertThat(exception.getMessage()).isEqualTo(refus.get(0).getMessage())
                    .contains("code de remise", "date de naissance");
        });
    }

    @Alors("l'activation est refusée")
    public void refusee() {
        assertThat(refus).isNotEmpty();
        assertThat(refus.get(refus.size() - 1)).isInstanceOf(ActivationRefusee.class);
    }

    @Alors("un compte de proche {string} est ouvert et lié au dossier de Rita")
    public void compteDuProche(String nom) {
        assertThat(refus).isEmpty();
        assertThat(compteOuvert().roles()).containsExactly(Role.ROLE_TS_PROCHE);
        assertThat(banc.consulter.consulter(infirmiere, banc.rita).prochesLies())
                .extracting(ConsulterLePortailDeLUsager.VueProcheLie::nom).containsExactly(nom);
    }

    @Alors("l'activation est refusée par la politique des mots de passe")
    public void refuseeParLaPolitique() {
        assertThat(refus).singleElement().isInstanceOf(RegleMetierViolee.class)
                .isNotInstanceOf(ActivationRefusee.class);
    }

    @Alors("l'état de l'invitation de Rita est {string}, sans essai compté")
    public void sansEssai(String etat) {
        etat(etat);
        assertThat(invitationDeRita().activation().echecs()).isZero();
    }
}
