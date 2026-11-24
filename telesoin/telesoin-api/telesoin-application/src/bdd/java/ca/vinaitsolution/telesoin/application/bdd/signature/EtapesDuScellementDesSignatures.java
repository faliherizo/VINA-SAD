package ca.vinaitsolution.telesoin.application.bdd.signature;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.SignatureElectroniqueDEssai;
import ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDeLaVerification;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.EtatDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.util.Map;

/** Étapes de « Sceau électronique des actes de signature et vérification » (US-444, CE-01 à CE-06, ADR-0093). */
public class EtapesDuScellementDesSignatures {

    private static final Map<String, ContexteAutorisation> PERSONNES = Map.of(
            "inf.tremblay", MondeDesSignatures.AUTRICE, "sup.roy", MondeDesSignatures.SUPERVISEUR,
            "ins.lavoie", MondeDesSignatures.INSCRIPTION);

    private MondeDesSignatures monde;
    private VueDeLaVerification verification;
    private RuntimeException refus;

    @Etantdonné("un établissement où {string} a rempli une fiche d'évaluation de plaie")
    public void etablissement(String autrice) {
        monde = new MondeDesSignatures();
        assertThat(autrice).isEqualTo(MondeDesSignatures.AUTRICE.identifiantUtilisateur());
    }

    @Etantdonné("l'établissement scelle ses actes par le fournisseur tiers")
    public void fournisseurTiers() {
        monde.fournisseurs.put(MondeDesSignatures.ICI, SignatureElectroniqueDEssai.FOURNISSEUR);
    }

    @Etantdonné("le fournisseur tiers ne répond plus")
    public void tiersInjoignable() {
        monde.tiers.rendreIndisponible();
    }

    @Etantdonné("une règle de la fiche exige la cosignature par {string}")
    public void regle(String role) {
        monde.regle("fiche-de-formulaire", role, null);
    }

    @Etantdonné("{string} a signé la fiche")
    public void aSigne(String qui) {
        monde.signer.signer(PERSONNES.get(qui), monde.usager, monde.deLaFiche());
    }

    @Quand("{string} signe la fiche")
    public void signe(String qui) {
        tenter(() -> monde.signer.signer(PERSONNES.get(qui), monde.usager, monde.deLaFiche()));
    }

    @Quand("le contenu de la fiche change")
    public void changer() {
        monde.questionnaires.reponses.replaceAll(reponse -> reponse.identifiant().equals(monde.fiche)
                ? new ReponseQuestionnaire(reponse.identifiant(), reponse.usager(), reponse.etablissement(),
                reponse.codeQuestionnaire(), reponse.numeroVersion(), reponse.repondueA(), reponse.auteur(),
                reponse.modeCollecte(), Map.of("ODEUR", "OUI"))
                : reponse);
    }

    @Quand("{string} refuse de cosigner la fiche au motif {string}")
    public void refuse(String qui, String motif) {
        monde.signer.refuser(PERSONNES.get(qui), monde.usager, monde.deLaFiche(), Etape.COSIGNATURE, motif);
    }

    @Quand("{string} vérifie la signature de la fiche")
    public void verifie(String qui) {
        try {
            verification = monde.signer.verifier(PERSONNES.get(qui), monde.usager, monde.deLaFiche());
        } catch (RuntimeException refuse) {
            refus = refuse;
        }
    }

    @Alors("le contenu est dit intact")
    public void intact() {
        assertThat(verification.contenuIntegre()).isTrue();
        assertThat(verification.empreinteRecalculee()).isEqualTo(verification.empreinteSignee());
    }

    @Alors("le contenu est dit modifié")
    public void modifie() {
        assertThat(verification.contenuIntegre()).isFalse();
        assertThat(verification.empreinteRecalculee()).isNotEqualTo(verification.empreinteSignee());
    }

    @Alors("la vérification compte {int} sceau {string} valide")
    public void valides(int nombre, String fournisseur) {
        sceaux(nombre, fournisseur, true);
    }

    @Alors("la vérification compte {int} sceau {string} invalide")
    public void invalides(int nombre, String fournisseur) {
        sceaux(nombre, fournisseur, false);
    }

    private void sceaux(int nombre, String fournisseur, boolean valide) {
        assertThat(verification.sceaux()).hasSize(nombre).allSatisfy(sceau -> {
            assertThat(sceau.fournisseur()).isEqualTo(fournisseur);
            assertThat(sceau.valide()).isEqualTo(valide);
        });
    }

    @Alors("aucun sceau n'est horodaté par un tiers")
    public void sansHorodatage() {
        assertThat(verification.sceaux()).allSatisfy(sceau -> {
            assertThat(sceau.horodate()).isFalse();
            assertThat(sceau.horodatage()).isNull();
        });
    }

    @Alors("chaque sceau est horodaté, attesté par {string} au niveau {string}")
    public void attestes(String signataire, String niveau) {
        assertThat(verification.sceaux()).allSatisfy(sceau -> {
            assertThat(sceau.horodate()).isTrue();
            assertThat(sceau.horodatage()).isNotNull();
            assertThat(sceau.signataire()).isEqualTo(signataire);
            assertThat(sceau.niveau()).isEqualTo(niveau);
        });
    }

    @Alors("la signature électronique est indisponible")
    public void indisponible() {
        assertThat(refus).isInstanceOf(SignatureElectroniqueIndisponible.class);
    }

    @Alors("la fiche reste {string} sans aucun sceau")
    public void resteNonSignee(String etat) {
        assertThat(monde.signer.consulter(MondeDesSignatures.AUTRICE, monde.usager, monde.deLaFiche()).etat())
                .isEqualTo(EtatDeSignature.valueOf(etat));
        assertThat(monde.signatures.nombreDeSceaux()).isZero();
    }

    @Alors("la vérification est refusée")
    public void verificationRefusee() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RuntimeException refuse) {
            refus = refuse;
        }
    }
}
