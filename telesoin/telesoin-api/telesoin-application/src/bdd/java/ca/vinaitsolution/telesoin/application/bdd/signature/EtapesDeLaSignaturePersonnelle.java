package ca.vinaitsolution.telesoin.application.bdd.signature;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.SignaturePersonnelleDEssai;
import ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDeLaSession;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.EnveloppeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.EtatDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EvenementDeSignatureRecu;
import ca.vinaitsolution.telesoin.domain.signature.IssueDeSignaturePersonnelle.Statut;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDAuthentification;
import ca.vinaitsolution.telesoin.domain.signature.SignaturePersonnelleEnCours;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Étapes de « Signature personnelle du professionnel » (US-496, CE-01 à CE-08, ADR-0126). */
public class EtapesDeLaSignaturePersonnelle {

    private static final Map<String, ContexteAutorisation> PERSONNES = Map.of(
            "inf.tremblay", MondeDesSignatures.AUTRICE, "sup.roy", MondeDesSignatures.SUPERVISEUR);
    private static final PreuveDAuthentification PREUVE = new PreuveDAuthentification(
            MondeDesSignatures.MAINTENANT.minusSeconds(20), Set.of("pwd", "otp"));

    private MondeDesSignatures monde;
    private VueDeLaSession session;
    private RuntimeException refus;

    @Etantdonné("un établissement qui exige la signature personnelle, où {string} a rempli une fiche de plaie")
    public void etablissement(String autrice) {
        monde = new MondeDesSignatures();
        monde.exigerLaSignaturePersonnelle();
        assertThat(autrice).isEqualTo(MondeDesSignatures.AUTRICE.identifiantUtilisateur());
    }

    @Etantdonné("l'établissement n'exige plus la signature personnelle")
    public void nonExigee() {
        monde.personnelles.clear();
    }

    @Etantdonné("la règle de la fiche exige la cosignature par {string}")
    public void regle(String role) {
        monde.regle("fiche-de-formulaire", role, null);
    }

    @Quand("{string} ouvre sa signature personnelle de la fiche")
    @Etantdonné("{string} a ouvert sa signature personnelle de la fiche")
    public void ouvre(String qui) {
        tenter(() -> session = monde.signerEnPersonne.ouvrir(PERSONNES.get(qui), monde.usager, monde.deLaFiche(),
                Etape.SIGNATURE, PREUVE, Locale.FRENCH));
    }

    @Etantdonné("le signataire signe chez le fournisseur")
    public void signeChezLeFournisseur() {
        monde.enPersonne.signer(enveloppe());
    }

    @Etantdonné("le signataire refuse chez le fournisseur")
    public void refuseChezLeFournisseur() {
        monde.enPersonne.changer(enveloppe(), Statut.REFUSEE);
    }

    @Etantdonné("{string} a signé la fiche en personne")
    public void aSigneEnPersonne(String qui) {
        ouvre(qui);
        signeChezLeFournisseur();
        conclut(qui);
    }

    @Quand("{string} cosigne la fiche en personne")
    public void cosigne(String qui) {
        session = monde.signerEnPersonne.ouvrir(PERSONNES.get(qui), monde.usager, monde.deLaFiche(), Etape.COSIGNATURE,
                PREUVE, Locale.FRENCH);
        signeChezLeFournisseur();
        conclut(qui);
    }

    @Quand("{string} conclut sa signature personnelle")
    public void conclut(String qui) {
        tenter(() -> monde.signerEnPersonne.conclure(PERSONNES.get(qui), monde.usager, monde.deLaFiche(), enveloppe()));
    }

    @Quand("{string} signe directement la fiche")
    public void signeDirectement(String qui) {
        tenter(() -> monde.signer.signer(PERSONNES.get(qui), monde.usager, monde.deLaFiche()));
    }

    @Quand("le fournisseur annonce deux fois l'expiration de l'enveloppe")
    public void expiration() {
        for (int fois = 0; fois < 2; fois++) {
            monde.evenements.recevoir(new EvenementDeSignatureRecu(SignaturePersonnelleDEssai.FOURNISSEUR,
                    "evenement-expiration-1", "envelope.expired", enveloppe(), Optional.of(Statut.EXPIREE),
                    MondeDesSignatures.MAINTENANT));
        }
    }

    @Alors("la session s'ouvre sur l'origine du fournisseur")
    public void origine() {
        assertThat(session.origine()).isEqualTo(SignaturePersonnelleDEssai.ORIGINE);
        assertThat(session.adresse()).startsWith(session.origine() + "/");
    }

    @Alors("le fournisseur a reçu l'empreinte de la fiche, le niveau {string} et les méthodes {string}")
    public void recu(String niveau, String methodes) {
        var demande = monde.enPersonne.derniereDemande();
        assertThat(demande.empreinte()).isEqualTo(monde.preuvesPersonnelles.parEnveloppe(enveloppe()).orElseThrow()
                .demande().empreinte());
        assertThat(demande.niveau().code()).isEqualTo(niveau);
        assertThat(((ca.vinaitsolution.telesoin.domain.signature.SignataireAtteste) demande.signataire()).preuve()
                .methodesEnTexte()).isEqualTo(methodes);
    }

    @Alors("la fiche est {string}")
    public void etat(String etat) {
        assertThat(monde.signer.consulter(MondeDesSignatures.AUTRICE, monde.usager, monde.deLaFiche()).etat())
                .isEqualTo(EtatDeSignature.valueOf(etat));
    }

    @Alors("la vérification montre {int} sceau horodaté valide avec sa preuve personnelle au niveau {string}")
    public void verification(int nombre, String niveau) {
        assertThat(monde.signer.verifier(MondeDesSignatures.AUTRICE, monde.usager, monde.deLaFiche()).sceaux())
                .hasSize(nombre).allSatisfy(sceau -> {
                    assertThat(sceau.valide()).isTrue();
                    assertThat(sceau.horodate()).isTrue();
                    assertThat(sceau.personnelle().niveau()).isEqualTo(niveau);
                    assertThat(sceau.personnelle().enveloppe()).isEqualTo(session.enveloppe());
                });
    }

    @Alors("la conclusion est refusée")
    @Alors("l'ouverture est refusée")
    public void refusee() {
        assertThat(refus).isInstanceOf(ActeDeSignatureEnConflit.class);
    }

    @Alors("la signature personnelle est {string}")
    public void etatPersonnel(String etat) {
        assertThat(monde.preuvesPersonnelles.parEnveloppe(enveloppe()).orElseThrow().etat())
                .isEqualTo(SignaturePersonnelleEnCours.Etat.valueOf(etat));
    }

    @Alors("un seul événement est consigné")
    public void unSeul() {
        assertThat(monde.preuvesPersonnelles.evenements).hasSize(1);
    }

    @Alors("{int} preuves personnelles sont conservées")
    public void preuves(int nombre) {
        assertThat(monde.preuvesPersonnelles.nombreDePreuves()).isEqualTo(nombre);
    }

    private EnveloppeDeSignature enveloppe() {
        return new EnveloppeDeSignature(session.enveloppe());
    }

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RuntimeException refuse) {
            refus = refuse;
        }
    }
}
