package ca.vinaitsolution.telesoin.application.bdd.usager;

import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.personnel;
import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.personnelDAilleurs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai;
import ca.vinaitsolution.telesoin.application.usager.CommandeDeRemise;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLePortailDeLUsager;
import ca.vinaitsolution.telesoin.application.usager.InviterAuPortail;
import ca.vinaitsolution.telesoin.application.usager.LierUnProche;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement.Nature;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.DureeDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLInvitation;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Étapes de « Invitation au portail de l'usager et liaison des proches » (US-642, CE-01 à CE-08). */
public class EtapesDuPortailDeLUsager {

    private final PortailDeLUsagerDEssai banc = new PortailDeLUsagerDEssai();
    private final ContexteAutorisation infirmiere = personnel(Role.ROLE_TS_INTERVENANT);
    private final Map<String, UUID> liaisons = new HashMap<>();
    private InviterAuPortail.InvitationRemise remise;
    private RuntimeException refus;

    private ConsulterLePortailDeLUsager.VuePortail portail() {
        return banc.consulter.consulter(infirmiere, banc.rita);
    }

    @Etantdonné("Rita qui accorde la finalité « portail »")
    public void accorderLePortail() {
        banc.declarerLePortail(banc.rita, Nature.ACCORD);
    }

    @Etantdonné("l'établissement qui retient une invitation de {int} heures")
    public void retenirLaDuree(int heures) {
        banc.duree.set(DureeDeLInvitation.enHeures(heures));
    }

    @Quand("l'infirmière invite Rita au portail")
    public void inviterRita() {
        refus = null;
        try {
            remise = banc.inviter.inviterLUsager(infirmiere, banc.rita, CommandeDeRemise.EN_PERSONNE);
        } catch (RuntimeException exception) {
            refus = exception;
        }
    }

    @Quand("l'infirmière révoque l'invitation de Rita")
    public void revoquer() {
        banc.revoquer.revoquer(infirmiere, banc.rita, UUID.fromString(remise.invitation().identifiant()));
    }

    @Quand("{int} heures passent sans activation")
    public void avancer(int heures) {
        banc.avancer(Duration.ofHours(heures));
    }

    @Quand("l'infirmière lie le proche {string} au dossier de Rita")
    public void lier(String identifiant) {
        refus = null;
        try {
            liaisons.put(identifiant, banc.lier.lier(infirmiere, banc.rita,
                    new LierUnProche.CommandeLiaison(identifiant, true, false, true)));
        } catch (RuntimeException exception) {
            refus = exception;
        }
    }

    @Quand("l'infirmière délie le proche {string}")
    public void delier(String identifiant) {
        banc.lier.delier(infirmiere, banc.rita, liaisons.get(identifiant));
    }

    @Quand("l'infirmière invite le nouveau proche {string}")
    public void inviterUnProche(String nom) {
        banc.inviter.inviterUnProche(infirmiere, banc.rita, new InviterAuPortail.CommandeProche(nom, true, false,
                false), CommandeDeRemise.EN_PERSONNE);
    }

    @Alors("l'invitation est refusée : {string}")
    @Alors("la liaison est refusée : {string}")
    public void refusee(String motif) {
        assertThat(refus).isNotNull().hasMessageContaining(motif);
    }

    @Alors("l'invitation de Rita est {string} et échoit dans {int} heures")
    public void active(String etat, int heures) {
        assertThat(refus).isNull();
        assertThat(remise.invitation().etat()).isEqualTo(EtatDeLInvitation.valueOf(etat));
        assertThat(Duration.between(remise.invitation().emiseA(), remise.invitation().echeance()))
                .isEqualTo(Duration.ofHours(heures));
    }

    @Alors("le code de remise compte {int} signes et n'est gardé qu'en empreinte")
    public void empreintes(int signes) {
        assertThat(remise.codeDeRemise()).hasSize(signes);
        assertThat(banc.invitations.contenu).singleElement().satisfies(gardee -> {
            assertThat(gardee.secrets().code().hexadecimal()).hasSize(64).doesNotContain(remise.codeDeRemise());
            assertThat(gardee.secrets().jeton().hexadecimal()).doesNotContain(remise.lienDActivation()
                    .substring(InviterAuPortail.ADRESSE_D_ACTIVATION.length()));
        });
    }

    @Alors("l'invitation de Rita est {string}")
    public void etat(String etat) {
        assertThat(portail().invitationDeLUsager().etat()).isEqualTo(EtatDeLInvitation.valueOf(etat));
    }

    @Alors("une nouvelle invitation de Rita peut partir")
    public void nouvelle() {
        inviterRita();
        assertThat(refus).isNull();
        assertThat(portail().invitationDeLUsager().etat()).isEqualTo(EtatDeLInvitation.ACTIVE);
    }

    @Alors("le pilotage ne peut pas inviter Rita")
    public void pilotageRefuse() {
        assertThatThrownBy(() -> banc.inviter.inviterLUsager(personnel(Role.ROLE_TS_PILOTAGE), banc.rita, CommandeDeRemise.EN_PERSONNE))
                .isInstanceOf(AccesRefuse.class);
    }

    @Alors("l'usager ne peut pas inviter Rita")
    public void usagerRefuse() {
        assertThatThrownBy(() -> banc.inviter.inviterLUsager(personnel(Role.ROLE_TS_USAGER), banc.rita, CommandeDeRemise.EN_PERSONNE))
                .isInstanceOf(AccesRefuse.class);
    }

    @Alors("l'infirmière d'un autre établissement ne trouve pas Rita")
    public void ailleurs() {
        assertThatThrownBy(() -> banc.inviter.inviterLUsager(personnelDAilleurs(), banc.rita, CommandeDeRemise.EN_PERSONNE))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Alors("les proches liés au dossier de Rita sont {string}")
    public void prochesLies(String noms) {
        assertThat(portail().prochesLies()).extracting(ConsulterLePortailDeLUsager.VueProcheLie::nom)
                .containsExactly(noms.split(", "));
    }

    @Alors("{int} invitations de proches sont actives au dossier de Rita")
    public void invitationsDeProches(int nombre) {
        assertThat(portail().invitationsDeProches()).hasSize(nombre)
                .allSatisfy(vue -> assertThat(vue.etat()).isEqualTo(EtatDeLInvitation.ACTIVE));
        assertThat(portail().invitationDeLUsager()).isNull();
    }
}
