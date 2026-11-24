package ca.vinaitsolution.telesoin.application.bdd.signature;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.signature.ConfigurerLesSignatures;
import ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures;
import ca.vinaitsolution.telesoin.application.signature.NotesDInterventionSignables;
import ca.vinaitsolution.telesoin.application.signature.SignerLesDocuments;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.Action;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueATraiter;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDuDocument;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.EtatDeSignature;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Étapes de « Signature des documents cliniques — cas d'utilisation » (US-408, CE-01 à CE-12). */
public class EtapesDeLaSignatureDesDocuments {

    private static final Map<String, ContexteAutorisation> PERSONNES = Map.of(
            "inf.tremblay", MondeDesSignatures.AUTRICE, "sup.roy", MondeDesSignatures.SUPERVISEUR,
            "chef.cote", MondeDesSignatures.CHEFFE, "ins.lavoie", MondeDesSignatures.INSCRIPTION);

    private MondeDesSignatures monde;
    private VueDuDocument vue;
    private RuntimeException refus;

    @Etantdonné("un établissement où {string} a rédigé une version de plan")
    public void etablissement(String autrice) {
        monde = new MondeDesSignatures();
        assertThat(autrice).isEqualTo(MondeDesSignatures.AUTRICE.identifiantUtilisateur());
    }

    @Etantdonné("une règle exige la cosignature par {string}")
    public void regle(String role) {
        monde.regle("version-de-plan", role, null);
    }

    @Etantdonné("une règle exige la cosignature par {string} et l'approbation par {string}")
    public void regle(String role, String approbateur) {
        monde.regle("version-de-plan", role, approbateur);
    }

    @Etantdonné("le rôle {string} est retiré à {string}")
    public void retirer(String role, String qui) {
        assertThat(role).isEqualTo(MondeDesSignatures.SUPERVISION);
        assertThat(qui).isEqualTo("sup.roy");
        monde.retirerLaSupervision();
    }

    @Quand("{string} lit l'état du plan")
    public void lit(String qui) {
        tenter(() -> monde.signer.consulter(PERSONNES.get(qui), monde.usager, monde.duPlan()));
    }

    @Quand("{string} lit l'état de la réponse de l'usager")
    public void litLaReponse(String qui) {
        tenter(() -> monde.signer.consulter(PERSONNES.get(qui), monde.usager,
                new SignerLesDocuments.Designation("fiche-de-formulaire", monde.ficheDeLUsager.toString())));
    }

    private SignerLesDocuments.Designation laNote() {
        return new SignerLesDocuments.Designation("note-d-intervention", monde.note.identifiant().toString());
    }

    @Quand("{string} signe sa note d'intervention")
    public void signeLaNote(String qui) {
        tenter(() -> monde.signer.signer(PERSONNES.get(qui), monde.usager, laNote()));
    }

    @Quand("{string} signe l'addenda de sa note")
    public void signeLAddenda(String qui) {
        tenter(() -> monde.signer.signer(PERSONNES.get(qui), monde.usager, new SignerLesDocuments.Designation(
                "addenda-de-note", NotesDInterventionSignables.identifiant(monde.note.identifiant(),
                monde.addenda.identifiant()))));
    }

    @Alors("sa note d'intervention reste {string}")
    public void noteReste(String etat) {
        assertThat(monde.signer.consulter(MondeDesSignatures.AUTRICE, monde.usager, laNote()).etat())
                .isEqualTo(EtatDeSignature.valueOf(etat));
    }

    @Etantdonné("{string} a signé le plan")
    public void aSigne(String qui) {
        signe(qui);
        assertThat(refus).isNull();
    }

    @Quand("{string} signe le plan")
    public void signe(String qui) {
        tenter(() -> monde.signer.signer(PERSONNES.get(qui), monde.usager, monde.duPlan()));
    }

    @Etantdonné("{string} a cosigné le plan")
    public void aCosigne(String qui) {
        cosigne(qui);
        assertThat(refus).isNull();
    }

    @Quand("{string} cosigne le plan")
    public void cosigne(String qui) {
        tenter(() -> monde.signer.cosigner(PERSONNES.get(qui), monde.usager, monde.duPlan()));
    }

    @Quand("{string} approuve le plan")
    public void approuve(String qui) {
        tenter(() -> monde.signer.approuver(PERSONNES.get(qui), monde.usager, monde.duPlan()));
    }

    @Quand("{string} refuse la cosignature du plan au motif {string}")
    public void refuse(String qui, String motif) {
        tenter(() -> monde.signer.refuser(PERSONNES.get(qui), monde.usager, monde.duPlan(), Etape.COSIGNATURE,
                motif));
    }

    @Quand("l'administratrice publie une règle pour {string} exigeant la cosignature par {string}")
    public void publie(String type, String role) {
        tenter(() -> {
            monde.configurer.publier(MondeDesSignatures.ADMINISTRATRICE, new ConfigurerLesSignatures.NouvelleRegle(
                    type, MondeDesSignatures.AUJOURD_HUI, true, role, null, "Essai"));
            return null;
        });
    }

    @Quand("{string} lit les règles de signature")
    public void litLesRegles(String qui) {
        tenter(() -> {
            monde.configurer.regles(PERSONNES.get(qui));
            return null;
        });
    }

    @Alors("l'état est {string} et les actions offertes sont {string}")
    public void etatEtActions(String etat, String action) {
        etat(etat);
        assertThat(vue.actions()).containsExactly(Action.valueOf(action));
    }

    @Alors("{string} ne se voit offrir aucune action")
    public void aucuneAction(String qui) {
        assertThat(monde.signer.consulter(PERSONNES.get(qui), monde.usager, monde.duPlan()).actions()).isEmpty();
    }

    @Alors("l'état est {string}")
    public void etat(String etat) {
        assertThat(refus).isNull();
        assertThat(vue.etat()).isEqualTo(EtatDeSignature.valueOf(etat));
    }

    @Alors("la signature consigne {string}, le rôle {string} et l'heure locale {string}")
    public void signature(String nom, String role, String heure) {
        assertThat(vue.actes().get(0).nom()).isEqualTo(nom);
        assertThat(vue.actes().get(0).qualite().code()).isEqualTo(role);
        assertThat(vue.actes().get(0).leLocal()).isEqualTo(heure);
    }

    @Alors("la file de {string} montre le plan {string}")
    public void fileMontre(String qui, String quoi) {
        List<VueATraiter> file = monde.file.aTraiter(PERSONNES.get(qui));
        Etape etape = "à cosigner".equals(quoi) ? Etape.COSIGNATURE : Etape.APPROBATION;
        assertThat(file).singleElement().satisfies(item -> {
            assertThat(item.document()).isEqualTo(monde.versionDuPlan());
            assertThat(item.etape()).isEqualTo(etape);
        });
    }

    @Alors("la file de {string} est vide")
    public void fileVide(String qui) {
        assertThat(monde.file.aTraiter(PERSONNES.get(qui))).isEmpty();
    }

    @Alors("le motif lu au document est {string}")
    public void motif(String motif) {
        assertThat(vue.actes().get(vue.actes().size() - 1).motif()).isEqualTo(motif);
    }

    @Alors("le geste est en conflit")
    public void conflit() {
        assertThat(refus).isInstanceOf(ActeDeSignatureEnConflit.class);
    }

    @Alors("le geste est refusé pour accès")
    public void refusePourAcces() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("le geste est introuvable")
    public void introuvable() {
        assertThat(refus).isInstanceOf(RessourceIntrouvable.class);
    }

    @Alors("le geste est refusé par une règle contenant {string}")
    public void regleViolee(String texte) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(texte);
    }

    private void tenter(Supplier<VueDuDocument> geste) {
        refus = null;
        try {
            VueDuDocument lue = geste.get();
            if (lue != null) {
                vue = lue;
            }
        } catch (RegleMetierViolee | AccesRefuse | RessourceIntrouvable | ActeDeSignatureEnConflit erreur) {
            refus = erreur;
        }
    }
}
