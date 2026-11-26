package ca.vinaitsolution.telesoin.application.signature;

import static ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures.AUTRICE;
import static ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures.CHEFFE;
import static ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures.ICI;
import static ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures.INSCRIPTION;
import static ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures.MAINTENANT;
import static ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures.SUPERVISEUR;
import static ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures.SUPERVISION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.SignaturePersonnelleDEssai;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDeLaSession;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDeLaSignaturePersonnelle;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDeLaVerification;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDuDocument;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.EnveloppeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.EtatDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EvenementDeSignatureRecu;
import ca.vinaitsolution.telesoin.domain.signature.IssueDeSignaturePersonnelle.Statut;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDAuthentification;
import ca.vinaitsolution.telesoin.domain.signature.SignataireAtteste;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import ca.vinaitsolution.telesoin.domain.signature.SignaturePersonnelleEnCours.Etat;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Devis 4.8 — signature personnelle chez le fournisseur : cas d'utilisation (ADR-0126)")
class SignerEnPersonneTest {

    static final PreuveDAuthentification PREUVE = new PreuveDAuthentification(MAINTENANT.minusSeconds(30),
            Set.of("pwd", "otp"));

    private MondeDesSignatures monde;

    @BeforeEach
    void preparer() {
        monde = new MondeDesSignatures();
        monde.exigerLaSignaturePersonnelle();
    }

    private VueDeLaSession ouvrir() {
        return monde.signerEnPersonne.ouvrir(AUTRICE, monde.usager, monde.deLaFiche(), Etape.SIGNATURE, PREUVE,
                Locale.CANADA_FRENCH);
    }

    private VueDuDocument conclure(VueDeLaSession session) {
        return monde.signerEnPersonne.conclure(AUTRICE, monde.usager, monde.deLaFiche(),
                new EnveloppeDeSignature(session.enveloppe()));
    }

    private EnveloppeDeSignature enveloppe(VueDeLaSession session) {
        return new EnveloppeDeSignature(session.enveloppe());
    }

    @Nested
    @DisplayName("ouvrir")
    class Ouvrir {

        @Test
        @DisplayName("l'autrice ouvre sa signature : l'empreinte, son identité attestée et le niveau exigé partent")
        void ouvre() {
            VueDeLaSession session = ouvrir();

            assertThat(session.origine()).isEqualTo(SignaturePersonnelleDEssai.ORIGINE);
            assertThat(session.adresse()).startsWith(SignaturePersonnelleDEssai.ORIGINE + "/integre/");
            assertThat(session.etape()).isEqualTo(Etape.SIGNATURE);
            var demande = monde.enPersonne.derniereDemande();
            assertThat(demande.niveau().code()).isEqualTo("renforce");
            assertThat(demande.langue()).isEqualTo("fr");
            assertThat(demande.signataire()).isEqualTo(new SignataireAtteste("inf.tremblay", "Julie Tremblay", PREUVE));
            assertThat(monde.preuvesPersonnelles.parEnveloppe(enveloppe(session))).hasValueSatisfying(ouverte -> {
                assertThat(ouverte.etat()).isEqualTo(Etat.EN_COURS);
                assertThat(ouverte.demande().authentification()).isEqualTo(PREUVE);
            });
        }

        @Test
        @DisplayName("un établissement qui ne l'exige pas : refusée, on signe directement")
        void nonExigee() {
            monde.personnelles.clear();

            assertThatThrownBy(SignerEnPersonneTest.this::ouvrir).isInstanceOf(ActeDeSignatureEnConflit.class)
                    .hasMessageContaining("n'exige pas");
        }

        @Test
        @DisplayName("les contrôles de l'acte précèdent l'ouverture : seule l'autrice signe, rien ne part sinon")
        void controles() {
            assertThatThrownBy(() -> monde.signerEnPersonne.ouvrir(SUPERVISEUR, monde.usager, monde.deLaFiche(),
                    Etape.SIGNATURE, PREUVE, Locale.FRENCH)).isInstanceOf(RuntimeException.class);
            assertThatThrownBy(() -> monde.signerEnPersonne.ouvrir(AUTRICE, monde.usager, monde.deLaFiche(),
                    Etape.COSIGNATURE, PREUVE, Locale.FRENCH)).isInstanceOf(ActeDeSignatureEnConflit.class);
            assertThatThrownBy(() -> monde.signerEnPersonne.ouvrir(INSCRIPTION, monde.usager, monde.deLaFiche(),
                    Etape.SIGNATURE, PREUVE, Locale.FRENCH)).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("fournisseur injoignable : rien n'est ouvert ni consigné")
        void indisponible() {
            monde.enPersonne.rendreIndisponible();

            assertThatThrownBy(SignerEnPersonneTest.this::ouvrir).isInstanceOf(SignatureElectroniqueIndisponible.class);
        }
    }

    @Nested
    @DisplayName("conclure")
    class Conclure {

        @Test
        @DisplayName("signée chez le fournisseur : l'acte, son sceau horodaté et sa preuve sont consignés ensemble")
        void consigne() {
            VueDeLaSession session = ouvrir();
            monde.enPersonne.signer(enveloppe(session));

            VueDuDocument vue = conclure(session);

            assertThat(vue.etat()).isEqualTo(EtatDeSignature.SIGNE);
            assertThat(monde.preuvesPersonnelles.nombreDePreuves()).isEqualTo(1);
            assertThat(monde.preuvesPersonnelles.parEnveloppe(enveloppe(session)).orElseThrow().etat())
                    .isEqualTo(Etat.CONCLUE);
            VueDeLaVerification verification = monde.signer.verifier(AUTRICE, monde.usager, monde.deLaFiche());
            assertThat(verification.sceaux()).singleElement().satisfies(sceau -> {
                assertThat(sceau.valide()).isTrue();
                assertThat(sceau.horodate()).isTrue();
                assertThat(sceau.personnelle().enveloppe()).isEqualTo(session.enveloppe());
                assertThat(sceau.personnelle().niveau()).isEqualTo("renforce");
                assertThat(sceau.personnelle().methodes()).containsExactly("otp", "pwd");
                assertThat(sceau.personnelle().authentifieeALocal()).isEqualTo("2026-11-19 09:59");
            });
        }

        @Test
        @DisplayName("pas encore signée : rien n'est consigné, la signature reste en attente")
        void pasSignee() {
            VueDeLaSession session = ouvrir();

            assertThatThrownBy(() -> conclure(session)).isInstanceOf(ActeDeSignatureEnConflit.class)
                    .hasMessageContaining("en_cours");
            assertThat(monde.preuvesPersonnelles.parEnveloppe(enveloppe(session)).orElseThrow().estEnAttente()).isTrue();
            assertThat(monde.signer.consulter(AUTRICE, monde.usager, monde.deLaFiche()).etat())
                    .isEqualTo(EtatDeSignature.NON_SIGNE);
        }

        @Test
        @DisplayName("refusée chez le fournisseur : la signature se clôt, aucun acte")
        void refusee() {
            VueDeLaSession session = ouvrir();
            monde.enPersonne.changer(enveloppe(session), Statut.REFUSEE);

            assertThatThrownBy(() -> conclure(session)).isInstanceOf(ActeDeSignatureEnConflit.class)
                    .hasMessageContaining("refusee");
            assertThat(monde.preuvesPersonnelles.parEnveloppe(enveloppe(session)).orElseThrow().etat())
                    .isEqualTo(Etat.REFUSEE);
            assertThatThrownBy(() -> conclure(session)).isInstanceOf(ActeDeSignatureEnConflit.class)
                    .hasMessageContaining("close");
        }

        @Test
        @DisplayName("le fournisseur a scellé une autre empreinte : refusé, aucun acte")
        void autreEmpreinte() {
            VueDeLaSession session = ouvrir();
            monde.enPersonne.signer(enveloppe(session));
            monde.enPersonne.falsifier(EmpreinteDuContenu.de("autre"));

            assertThatThrownBy(() -> conclure(session)).isInstanceOf(ActeDeSignatureEnConflit.class)
                    .hasMessageContaining("autre empreinte");
            assertThat(monde.preuvesPersonnelles.nombreDePreuves()).isZero();
        }

        @Test
        @DisplayName("le contenu a changé depuis l'ouverture : refusé, aucun acte")
        void contenuChange() {
            VueDeLaSession session = ouvrir();
            monde.enPersonne.signer(enveloppe(session));
            monde.questionnaires.reponses.replaceAll(reponse -> reponse.identifiant().equals(monde.fiche)
                    ? new ReponseQuestionnaire(reponse.identifiant(), reponse.usager(), reponse.etablissement(),
                    reponse.codeQuestionnaire(), reponse.numeroVersion(), reponse.repondueA(), reponse.auteur(),
                    reponse.modeCollecte(), Map.of("ODEUR", "OUI")) : reponse);

            assertThatThrownBy(() -> conclure(session)).isInstanceOf(ActeDeSignatureEnConflit.class);
            assertThat(monde.preuvesPersonnelles.nombreDePreuves()).isZero();
        }

        @Test
        @DisplayName("seule la personne qui l'a ouverte la conclut, sur ce document")
        void personneEtDocument() {
            VueDeLaSession session = ouvrir();
            monde.enPersonne.signer(enveloppe(session));

            assertThatThrownBy(() -> monde.signerEnPersonne.conclure(SUPERVISEUR, monde.usager, monde.deLaFiche(),
                    enveloppe(session))).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> monde.signerEnPersonne.conclure(AUTRICE, monde.usager, monde.duPlan(),
                    enveloppe(session))).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> monde.signerEnPersonne.conclure(AUTRICE, monde.usager, monde.deLaFiche(),
                    new EnveloppeDeSignature(UUID.randomUUID().toString()))).isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("cosignature en personne par le superviseur, après la signature en personne de l'autrice")
        void cosignature() {
            monde.regle("fiche-de-formulaire", SUPERVISION, null);
            VueDeLaSession signature = ouvrir();
            monde.enPersonne.signer(enveloppe(signature));
            conclure(signature);

            VueDeLaSession cosignature = monde.signerEnPersonne.ouvrir(SUPERVISEUR, monde.usager, monde.deLaFiche(),
                    Etape.COSIGNATURE, PREUVE, Locale.ENGLISH);
            monde.enPersonne.signer(enveloppe(cosignature));
            VueDuDocument vue = monde.signerEnPersonne.conclure(SUPERVISEUR, monde.usager, monde.deLaFiche(),
                    enveloppe(cosignature));

            assertThat(vue.etat()).isEqualTo(EtatDeSignature.SIGNE);
            assertThat(monde.preuvesPersonnelles.nombreDePreuves()).isEqualTo(2);
        }

        @Test
        @DisplayName("l'acte direct est refusé là où la signature personnelle est exigée")
        void acteDirectRefuse() {
            assertThatThrownBy(() -> monde.signer.signer(AUTRICE, monde.usager, monde.deLaFiche()))
                    .isInstanceOf(ActeDeSignatureEnConflit.class).hasMessageContaining("signature personnelle");
        }
    }

    @Nested
    @DisplayName("consulter et annuler")
    class ConsulterEtAnnuler {

        @Test
        @DisplayName("l'état du document dit l'exigence, le niveau, l'origine, et la dernière signature de la personne")
        void consulter() {
            VueDeLaSignaturePersonnelle avant = monde.signer.consulter(AUTRICE, monde.usager, monde.deLaFiche())
                    .signaturePersonnelle();
            VueDeLaSession session = ouvrir();
            VueDeLaSignaturePersonnelle apres = monde.signer.consulter(AUTRICE, monde.usager, monde.deLaFiche())
                    .signaturePersonnelle();

            assertThat(avant.exigee()).isTrue();
            assertThat(avant.derniere()).isNull();
            assertThat(apres.niveau()).isEqualTo("renforce");
            assertThat(apres.origine()).isEqualTo(SignaturePersonnelleDEssai.ORIGINE);
            assertThat(apres.derniere().enveloppe()).isEqualTo(session.enveloppe());
            assertThat(apres.derniere().etat()).isEqualTo("EN_COURS");
            assertThat(apres.derniere().ouverteLeLocal()).isEqualTo("2026-11-19 10:00");
            assertThat(monde.signer.consulter(CHEFFE, monde.usager, monde.deLaFiche()).signaturePersonnelle().derniere())
                    .isNull();
        }

        @Test
        @DisplayName("consulter là où elle n'est pas exigée : rien, sauf une signature personnelle encore ouverte")
        void consulterNonExigee() {
            VueDeLaSession session = ouvrir();
            assertThat(monde.signer.consulter(SUPERVISEUR, monde.usager, monde.deLaFiche()).signaturePersonnelle()
                    .exigee()).isTrue();
            monde.personnelles.clear();

            VueDeLaSignaturePersonnelle autrice = monde.signer.consulter(AUTRICE, monde.usager, monde.deLaFiche())
                    .signaturePersonnelle();

            assertThat(autrice.exigee()).isFalse();
            assertThat(autrice.origine()).isNull();
            assertThat(autrice.derniere().enveloppe()).isEqualTo(session.enveloppe());
            assertThat(monde.signer.consulter(SUPERVISEUR, monde.usager, monde.deLaFiche()).signaturePersonnelle())
                    .isNull();
        }

        @Test
        @DisplayName("annuler : l'enveloppe est abandonnée chez le fournisseur et la signature se clôt")
        void annuler() {
            VueDeLaSession session = ouvrir();

            monde.signerEnPersonne.annuler(AUTRICE, monde.usager, monde.deLaFiche(), enveloppe(session));

            assertThat(monde.preuvesPersonnelles.parEnveloppe(enveloppe(session)).orElseThrow().etat())
                    .isEqualTo(Etat.ANNULEE);
            assertThatThrownBy(() -> monde.signerEnPersonne.annuler(AUTRICE, monde.usager, monde.deLaFiche(),
                    enveloppe(session))).isInstanceOf(ActeDeSignatureEnConflit.class);
        }

        @Test
        @DisplayName("annuler une signature déjà faite chez le fournisseur : refusé, elle se consigne")
        void annulerSignee() {
            VueDeLaSession session = ouvrir();
            monde.evenements.recevoir(evenement(session, "e-signee-001", Optional.of(Statut.SIGNEE)));

            assertThatThrownBy(() -> monde.signerEnPersonne.annuler(AUTRICE, monde.usager, monde.deLaFiche(),
                    enveloppe(session))).isInstanceOf(ActeDeSignatureEnConflit.class).hasMessageContaining("consignez");
        }
    }

    private static EvenementDeSignatureRecu evenement(VueDeLaSession session, String identifiant,
                                                      Optional<Statut> annonce) {
        return new EvenementDeSignatureRecu(SignaturePersonnelleDEssai.FOURNISSEUR, identifiant, "signer.signed",
                new EnveloppeDeSignature(session.enveloppe()), annonce, MAINTENANT);
    }

    @Nested
    @DisplayName("événements du fournisseur")
    class Evenements {

        @Test
        @DisplayName("un événement change l'état une fois; livré deux fois, il n'est traité qu'une fois")
        void idempotent() {
            VueDeLaSession session = ouvrir();

            assertThat(monde.evenements.recevoir(evenement(session, "e-signee-001", Optional.of(Statut.SIGNEE))))
                    .isTrue();
            assertThat(monde.evenements.recevoir(evenement(session, "e-signee-001", Optional.of(Statut.SIGNEE))))
                    .isFalse();
            assertThat(monde.preuvesPersonnelles.parEnveloppe(enveloppe(session)).orElseThrow().etat())
                    .isEqualTo(Etat.SIGNEE);
            assertThat(monde.preuvesPersonnelles.evenements).hasSize(1);
        }

        @Test
        @DisplayName("un événement sans état annoncé, d'un autre fournisseur ou sur une enveloppe inconnue est consigné "
                + "sans effet")
        void sansEffet() {
            VueDeLaSession session = ouvrir();

            monde.evenements.recevoir(evenement(session, "e-envoyee-01", Optional.empty()));
            monde.evenements.recevoir(new EvenementDeSignatureRecu("autre", "e-autre-0001", "signer.signed",
                    enveloppe(session), Optional.of(Statut.SIGNEE), MAINTENANT));
            monde.evenements.recevoir(new EvenementDeSignatureRecu(SignaturePersonnelleDEssai.FOURNISSEUR,
                    "e-inconnue-01", "signer.signed", new EnveloppeDeSignature(UUID.randomUUID().toString()),
                    Optional.of(Statut.SIGNEE), MAINTENANT));

            assertThat(monde.preuvesPersonnelles.parEnveloppe(enveloppe(session)).orElseThrow().etat())
                    .isEqualTo(Etat.EN_COURS);
            assertThat(monde.preuvesPersonnelles.evenements).hasSize(3);
        }

        @Test
        @DisplayName("une expiration annoncée clôt la signature")
        void expiration() {
            VueDeLaSession session = ouvrir();

            monde.evenements.recevoir(evenement(session, "e-expiree-01", Optional.of(Statut.EXPIREE)));

            assertThat(monde.preuvesPersonnelles.parEnveloppe(enveloppe(session)).orElseThrow().etat())
                    .isEqualTo(Etat.EXPIREE);
        }
    }

    @Test
    @DisplayName("registre : un fournisseur non configuré est indisponible; aucun, nulle part exigée")
    void registre() {
        assertThatThrownBy(() -> SignaturesPersonnelles.aucune().de("vinasign"))
                .isInstanceOf(SignatureElectroniqueIndisponible.class);
        assertThat(SignaturesPersonnelles.aucune().reglage(ICI)).isEmpty();
        assertThat(new SignaturesPersonnelles(List.of(), etablissement -> Optional.empty())
                .reglage(new IdentifiantEtablissement("XX"))).isEmpty();
        assertThatThrownBy(() -> new ReglageDeSignaturePersonnelle(null, null, null))
                .isInstanceOf(NullPointerException.class);
    }
}
