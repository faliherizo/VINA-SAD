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

import ca.vinaitsolution.telesoin.application.doubles.SignatureElectroniqueDEssai;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDeLaVerification;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.Intervenant;
import ca.vinaitsolution.telesoin.domain.signature.SceauDUnAutreFournisseur;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Devis 4.8 — sceau électronique de chaque acte et vérification de la signature (ADR-0093)")
class ScellementApplicationTest {

    private final MondeDesSignatures monde = new MondeDesSignatures();

    /** Le contenu de la fiche change sous la signature : une réponse différente, même identifiant. */
    private void modifierLaFiche() {
        monde.questionnaires.reponses.replaceAll(reponse -> reponse.identifiant().equals(monde.fiche)
                ? new ReponseQuestionnaire(monde.fiche, monde.usager, ICI, "EVAL-PLAIE", 1, MAINTENANT, "inf.tremblay",
                reponse.modeCollecte(), Map.of("ODEUR", "OUI"))
                : reponse);
    }

    @Test
    @DisplayName("par défaut, chaque acte accordé est scellé en interne; la vérification recalcule l'empreinte")
    void interneParDefaut() {
        monde.regle("fiche-de-formulaire", SUPERVISION, null);
        monde.signer.signer(AUTRICE, monde.usager, monde.deLaFiche());
        monde.signer.cosigner(SUPERVISEUR, monde.usager, monde.deLaFiche());

        VueDeLaVerification verification = monde.signer.verifier(CHEFFE, monde.usager, monde.deLaFiche());

        assertThat(verification.contenuIntegre()).isTrue();
        assertThat(verification.empreinteRecalculee()).isEqualTo(verification.empreinteSignee()).hasSize(64);
        assertThat(verification.fuseau()).isEqualTo("America/Toronto");
        assertThat(verification.sceaux()).hasSize(2).allSatisfy(sceau -> {
            assertThat(sceau.fournisseur()).isEqualTo("interne");
            assertThat(sceau.valide()).isTrue();
            assertThat(sceau.horodate()).isFalse();
            assertThat(sceau.signataire()).isNull();
            assertThat(sceau.horodatage()).isNull();
            assertThat(sceau.horodatageLocal()).isNull();
            assertThat(sceau.niveau()).isNull();
            assertThat(sceau.scelleLeLocal()).isEqualTo("2026-11-19 10:00");
        });
        assertThat(verification.sceaux()).extracting(VuesDesSignatures.VueDuSceau::etape)
                .containsExactly(Etape.SIGNATURE, Etape.COSIGNATURE);
        assertThat(verification.sceaux().get(1).nom()).isEqualTo("sup.roy");
    }

    @Test
    @DisplayName("l'établissement configuré pour un tiers fait sceller chaque acte par lui, horodaté et attesté")
    void tiersConfigure() {
        monde.fournisseurs.put(ICI, SignatureElectroniqueDEssai.FOURNISSEUR);
        monde.regle("fiche-de-formulaire", null, "PILOTAGE");
        monde.signer.signer(AUTRICE, monde.usager, monde.deLaFiche());
        monde.signer.approuver(CHEFFE, monde.usager, monde.deLaFiche());

        VueDeLaVerification verification = monde.signer.verifier(AUTRICE, monde.usager, monde.deLaFiche());

        assertThat(verification.sceaux()).hasSize(2).allSatisfy(sceau -> {
            assertThat(sceau.fournisseur()).isEqualTo(SignatureElectroniqueDEssai.FOURNISSEUR);
            assertThat(sceau.valide()).isTrue();
            assertThat(sceau.horodate()).isTrue();
            assertThat(sceau.signataire()).isEqualTo(SignatureElectroniqueDEssai.SIGNATAIRE);
            assertThat(sceau.horodatage()).isEqualTo(MAINTENANT);
            assertThat(sceau.horodatageLocal()).isEqualTo("2026-11-19 10:00");
            assertThat(sceau.niveau()).isEqualTo("CAdES-B-T");
        });
    }

    @Test
    @DisplayName("un contenu modifié après la signature rend chaque sceau invalide, quel que soit le fournisseur")
    void contenuModifie() {
        monde.fournisseurs.put(ICI, SignatureElectroniqueDEssai.FOURNISSEUR);
        monde.signer.signer(AUTRICE, monde.usager, monde.deLaFiche());
        modifierLaFiche();

        VueDeLaVerification verification = monde.signer.verifier(AUTRICE, monde.usager, monde.deLaFiche());

        assertThat(verification.contenuIntegre()).isFalse();
        assertThat(verification.empreinteRecalculee()).isNotEqualTo(verification.empreinteSignee());
        assertThat(verification.sceaux()).singleElement().satisfies(sceau -> assertThat(sceau.valide()).isFalse());
    }

    @Test
    @DisplayName("fournisseur injoignable : l'acte n'est pas consigné, rien n'est scellé, la personne réessaie")
    void indisponible() {
        monde.fournisseurs.put(ICI, SignatureElectroniqueDEssai.FOURNISSEUR);
        monde.tiers.rendreIndisponible();

        assertThatThrownBy(() -> monde.signer.signer(AUTRICE, monde.usager, monde.deLaFiche()))
                .isInstanceOf(SignatureElectroniqueIndisponible.class);
        assertThat(monde.signatures.nombreDeSceaux()).isZero();
        assertThatThrownBy(() -> monde.signer.verifier(AUTRICE, monde.usager, monde.deLaFiche()))
                .isInstanceOf(ActeDeSignatureEnConflit.class);
    }

    @Test
    @DisplayName("un sceau est vérifié par son fournisseur, même quand la configuration a changé depuis")
    void verificationParLeFournisseurQuiAScelle() {
        monde.fournisseurs.put(ICI, SignatureElectroniqueDEssai.FOURNISSEUR);
        monde.signer.signer(AUTRICE, monde.usager, monde.deLaFiche());
        monde.fournisseurs.remove(ICI);

        assertThat(monde.signer.verifier(AUTRICE, monde.usager, monde.deLaFiche()).sceaux())
                .singleElement().satisfies(sceau -> {
                    assertThat(sceau.fournisseur()).isEqualTo(SignatureElectroniqueDEssai.FOURNISSEUR);
                    assertThat(sceau.valide()).isTrue();
                });
    }

    @Test
    @DisplayName("un refus n'est pas scellé; un acte sans sceau est dit tel, jamais valide par défaut")
    void refusEtActeSansSceau() {
        monde.regle("fiche-de-formulaire", SUPERVISION, null);
        monde.signer.signer(AUTRICE, monde.usager, monde.deLaFiche());
        monde.signer.refuser(SUPERVISEUR, monde.usager, monde.deLaFiche(), Etape.COSIGNATURE, "Objectif imprécis");
        assertThat(monde.signatures.nombreDeSceaux()).isOne();

        MondeDesSignatures sansSceau = new MondeDesSignatures();
        sansSceau.signatures.ouvrir(DossierDeSignature.signer(
                UUID.randomUUID(), new FichesDeFormulaireSignables(sansSceau.questionnaires)
                        .document(AUTRICE, sansSceau.usager, sansSceau.fiche.toString()).orElseThrow(),
                DossierDeSignature.RegleAppliquee.de(Optional.empty()),
                new Intervenant("inf.tremblay", "Julie Tremblay",
                        List.of(new Intervenant.Role("INTERVENANT",
                                "Intervenant")), Optional.empty()), MAINTENANT, UUID.randomUUID()));

        assertThat(sansSceau.signer.verifier(AUTRICE, sansSceau.usager, sansSceau.deLaFiche()).sceaux())
                .singleElement().satisfies(sceau -> {
                    assertThat(sceau.fournisseur()).isNull();
                    assertThat(sceau.valide()).isFalse();
                    assertThat(sceau.scelleLe()).isNull();
                    assertThat(sceau.nom()).isEqualTo("Julie Tremblay");
                });
    }

    @Test
    @DisplayName("vérifier exige la permission de consulter les signatures et un document de l'établissement")
    void droits() {
        monde.signer.signer(AUTRICE, monde.usager, monde.deLaFiche());
        assertThatThrownBy(() -> monde.signer.verifier(INSCRIPTION, monde.usager, monde.deLaFiche()))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> monde.signer.verifier(MondeDesSignatures.VOISINE, monde.usager, monde.deLaFiche()))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    @DisplayName("un fournisseur nommé mais absent du registre est une indisponibilité, non une signature inventée")
    void fournisseurInconnu() {
        FournisseursDeSignatureElectronique registre = new FournisseursDeSignatureElectronique(
                List.of(new SignatureAuthentifieeInterne(Clock.fixed(MAINTENANT, ZoneOffset.UTC))),
                etablissement -> "absent");
        assertThatThrownBy(() -> registre.pour(IdentifiantEtablissement.capitaleNationale()))
                .isInstanceOf(SignatureElectroniqueIndisponible.class).hasMessageContaining("« absent »");
        assertThat(registre.de("interne").fournisseur()).isEqualTo("interne");
    }

    @Test
    @DisplayName("la signature interne ne vérifie pas le sceau d'un tiers")
    void interneRefuseUnSceauTiers() {
        SignatureAuthentifieeInterne interne = new SignatureAuthentifieeInterne(Clock.fixed(MAINTENANT, ZoneOffset.UTC));
        EmpreinteDuContenu empreinte = EmpreinteDuContenu.de("nature=fiche\n");
        SceauElectronique tiers = new SignatureElectroniqueDEssai(Clock.fixed(MAINTENANT, ZoneOffset.UTC))
                .sceller(empreinte);
        assertThatThrownBy(() -> interne.verifier(empreinte, tiers)).isInstanceOf(SceauDUnAutreFournisseur.class);
    }
}
