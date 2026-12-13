package ca.vinaitsolution.telesoin.application.bdd.usager;

import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.personnel;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai;
import ca.vinaitsolution.telesoin.application.usager.CommandeDeRemise;
import ca.vinaitsolution.telesoin.application.usager.InviterAuPortail;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement.Nature;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.MessageDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.PartDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.RemiseDeLInvitation;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.util.List;
import java.util.function.Supplier;

/** Étapes de « Canaux de remise de l'invitation au portail » (US-644, CE-01 à CE-08). */
public class EtapesDesCanauxDeRemise {

    private final PortailDeLUsagerDEssai banc = new PortailDeLUsagerDEssai();
    private final ContexteAutorisation infirmiere = personnel(Role.ROLE_TS_INTERVENANT);
    private String telephone;
    private String courriel;
    private IdentifiantUsager rita;
    private InviterAuPortail.InvitationRemise remise;
    private RuntimeException refus;

    /** Rita s'inscrit au premier geste, avec les coordonnées que le scénario lui a données, et accorde le portail. */
    private IdentifiantUsager rita() {
        if (rita == null) {
            rita = banc.inscrireAvecCoordonnees(telephone, courriel);
            banc.declarerLePortail(rita, Nature.ACCORD);
        }
        return rita;
    }

    private static CommandeDeRemise commande(String lien, String code) {
        return new CommandeDeRemise(new RemiseDeLInvitation(CanalDeRemise.valueOf(lien), CanalDeRemise.valueOf(code)),
                LangueDeLInvitation.FRANCAIS);
    }

    private void tenter(Supplier<InviterAuPortail.InvitationRemise> geste) {
        refus = null;
        remise = null;
        try {
            remise = geste.get();
        } catch (RuntimeException exception) {
            refus = exception;
        }
    }

    @Etantdonné("la fiche de Rita qui porte le courriel {string}")
    public void courriel(String adresse) {
        courriel = adresse;
    }

    @Etantdonné("la fiche de Rita qui porte le téléphone {string}")
    public void telephone(String numero) {
        telephone = numero;
    }

    @Etantdonné("aucun fournisseur de textos")
    public void aucunFournisseurDeTextos() {
        banc.textos.disponible.set(false);
    }

    @Etantdonné("le relais de courriel en panne")
    public void relaisEnPanne() {
        banc.courriels.enPanne.set(true);
    }

    @Quand("le relais de courriel revient")
    public void relaisRevient() {
        banc.courriels.enPanne.set(false);
    }

    @Quand("l'infirmière remet l'invitation de Rita : lien par {string}, code par {string}")
    public void remettre(String lien, String code) {
        tenter(() -> banc.inviter.inviterLUsager(infirmiere, rita(), commande(lien, code)));
    }

    @Quand("l'infirmière invite le proche {string} : lien par {string}, code par {string}")
    public void inviterUnProche(String nom, String lien, String code) {
        tenter(() -> banc.inviter.inviterUnProche(infirmiere, rita(),
                new InviterAuPortail.CommandeProche(nom, true, false, false), commande(lien, code)));
    }

    @Alors("un courriel part à {string} et ne porte que le lien")
    public void courrielDuLien(String adresse) {
        assertThat(banc.courriels.remis).last().satisfies(message -> partSeule(message, adresse,
                PartDeLInvitation.LIEN));
    }

    @Alors("un texto part au {string} et ne porte que le code")
    public void textoDuCode(String numero) {
        assertThat(banc.textos.remis).singleElement().satisfies(message -> partSeule(message, numero,
                PartDeLInvitation.CODE));
    }

    private static void partSeule(MessageDInvitation message, String destinataire, PartDeLInvitation part) {
        assertThat(message.destinataire()).isEqualTo(destinataire);
        assertThat(message.part()).isEqualTo(part);
        if (part == PartDeLInvitation.LIEN) {
            assertThat(message.valeur()).startsWith(PortailDeLUsagerDEssai.ORIGINE + "/activation#jeton=");
        } else {
            assertThat(message.valeur()).matches("[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]{8}");
        }
    }

    @Alors("seul le code est montré à l'infirmière")
    public void codeSeul() {
        assertThat(remise.codeDeRemise()).hasSize(8);
        assertThat(remise.lienDActivation()).isNull();
    }

    @Alors("rien n'est montré à l'infirmière")
    public void rienAMontrer() {
        assertThat(remise.codeDeRemise()).isNull();
        assertThat(remise.lienDActivation()).isNull();
    }

    @Alors("le code et le lien sont montrés une seule fois à l'infirmière")
    public void codeEtLien() {
        assertThat(refus).isNull();
        assertThat(remise.codeDeRemise()).hasSize(8);
        assertThat(remise.lienDActivation()).startsWith(InviterAuPortail.ADRESSE_D_ACTIVATION);
    }

    @Alors("rien ne part à distance")
    public void rienNePart() {
        assertThat(banc.courriels.remis).isEmpty();
        assertThat(banc.textos.remis).isEmpty();
    }

    @Alors("le journal retient {string}")
    public void journal(String precision) {
        assertThat(remise.precisionAuJournal()).isEqualTo(precision);
    }

    @Alors("la remise est refusée : {string}")
    public void refusee(String motif) {
        assertThat(refus).isNotNull().hasMessageContaining(motif);
    }

    @Alors("aucune invitation de Rita n'est émise")
    public void aucuneInvitation() {
        assertThat(banc.invitations.contenu).isEmpty();
        assertThat(List.copyOf(banc.courriels.remis)).isEmpty();
    }
}
