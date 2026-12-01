package ca.vinaitsolution.telesoin.application.bdd.signature;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.signature.ConfigurerLesSignatures.NouvelleEtape;
import ca.vinaitsolution.telesoin.application.signature.ConfigurerLesSignatures.NouvelleRegle;
import ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures;
import ca.vinaitsolution.telesoin.application.signature.SignerLesDocuments;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.Action;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDuDocument;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueEtapeDuCircuit;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RefusMotive;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** Étapes de « Circuit de signatures par groupes ordonnés, selon le type de plan » (US-556, CE-01 à CE-08). */
public class EtapesDuCircuitDeSignature {

    private MondeDesSignatures monde;
    private Map<String, ContexteAutorisation> personnes;
    private String equipe;
    private VueDuDocument vue;
    private RuntimeException refus;

    @Etantdonné("une version de PTI rédigée par {string}, deux superviseurs et une équipe de soins")
    public void monde(String autrice) {
        monde = new MondeDesSignatures();
        assertThat(autrice).isEqualTo(MondeDesSignatures.AUTRICE.identifiantUtilisateur());
        equipe = monde.equipe("Soins à domicile", "chef.cote");
        personnes = Map.of("inf.tremblay", MondeDesSignatures.AUTRICE, "sup.roy", MondeDesSignatures.SUPERVISEUR,
                "sup.leblanc", monde.superviseur("sup.leblanc"), "chef.cote", MondeDesSignatures.CHEFFE,
                "inf.dube", new ContexteAutorisation("inf.dube", MondeDesSignatures.ICI, Set.of(),
                        Set.of(Role.ROLE_TS_INTERVENANT)));
    }

    @Etantdonné("la matrice confie le {string} à {int} cosignatures de {string} puis à l'approbation de l'équipe")
    public void matrice(String typeDePlan, int nombre, String role) {
        monde.configurer.publier(MondeDesSignatures.ADMINISTRATRICE, new NouvelleRegle("version-de-plan",
                monde.typeDePlan(typeDePlan).toString(), MondeDesSignatures.AUJOURD_HUI, true, null, null,
                List.of(new NouvelleEtape(Etape.COSIGNATURE, "ROLE", role, nombre),
                        new NouvelleEtape(Etape.APPROBATION, "EQUIPE", equipe, 1)), "Matrice " + typeDePlan));
    }

    @Etantdonné("la règle générale exige la cosignature par {string}")
    public void regleGenerale(String role) {
        monde.regle("version-de-plan", role, null);
    }

    @Etantdonné("{string} a signé le plan du circuit")
    @Quand("{string} signe le plan du circuit")
    public void signe(String qui) {
        tenter(() -> monde.signer.signer(personnes.get(qui), monde.usager, monde.duPlan()));
    }

    @Etantdonné("{string} a cosigné le plan du circuit")
    @Quand("{string} cosigne le plan du circuit")
    public void cosigne(String qui) {
        tenter(() -> monde.signer.cosigner(personnes.get(qui), monde.usager, monde.duPlan()));
    }

    @Quand("{string} approuve le plan du circuit")
    public void approuve(String qui) {
        tenter(() -> monde.signer.approuver(personnes.get(qui), monde.usager, monde.duPlan()));
    }

    @Quand("{string} refuse de cosigner le plan du circuit")
    public void refuse(String qui) {
        tenter(() -> monde.signer.refuser(personnes.get(qui), monde.usager, monde.duPlan(), Etape.COSIGNATURE,
                "Retour à l'autrice : objectif à préciser"));
    }

    @Quand("{string} lit le circuit du plan")
    public void lit(String qui) {
        tenter(() -> monde.signer.consulter(personnes.get(qui), monde.usager, monde.duPlan()));
    }

    @Quand("le plan est révisé")
    public void reviser() {
        monde.reviser();
    }

    @Quand("l'administratrice confie le {string} au rôle désactivé {string}")
    public void roleDesactive(String typeDePlan, String role) {
        try {
            monde.configurer.publier(MondeDesSignatures.ADMINISTRATRICE, new NouvelleRegle("version-de-plan",
                    monde.typeDePlan(typeDePlan).toString(), MondeDesSignatures.AUJOURD_HUI, true, null, null,
                    List.of(new NouvelleEtape(Etape.COSIGNATURE, "ROLE", role, 1)), "Rôle retiré"));
        } catch (RegleMetierViolee refusee) {
            refus = refusee;
        }
    }

    @Alors("le plan est à l'état {string} et ses étapes sont {string}")
    public void etat(String etat, String etapes) {
        assertThat(refus).as("aucun refus attendu").isNull();
        assertThat(vue.etat().name()).isEqualTo(etat);
        assertThat(vue.circuit().etapes().stream().map(VueEtapeDuCircuit::etat).map(Enum::name)
                .collect(Collectors.joining(", "))).isEqualTo(etapes);
    }

    @Alors("{string} ne se voit offrir aucune action sur le plan du circuit")
    public void aucuneAction(String qui) {
        assertThat(monde.signer.consulter(personnes.get(qui), monde.usager, monde.duPlan()).actions()).isEmpty();
    }

    @Alors("{string} se voit offrir {string} sur le plan du circuit")
    public void action(String qui, String action) {
        assertThat(monde.signer.consulter(personnes.get(qui), monde.usager, monde.duPlan()).actions())
                .containsExactly(Action.valueOf(action));
    }

    @Alors("la file de {string} montre le plan à l'étape {int} du circuit")
    public void file(String qui, int rang) {
        assertThat(monde.file.aTraiter(personnes.get(qui))).singleElement()
                .satisfies(item -> assertThat(item.rang()).isEqualTo(rang));
    }

    @Alors("l'acte du circuit est refusé pour accès")
    public void refuseAcces() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("la version 2 signée par {string} attend la cosignature de {string} depuis l'étape 1")
    public void nouvelleVersion(String autrice, String qui) {
        SignerLesDocuments.Designation revise = monde.duPlanRevise();
        monde.signer.signer(personnes.get(autrice), monde.usager, revise);
        VueDuDocument nouvelle = monde.signer.consulter(personnes.get(qui), monde.usager, revise);
        assertThat(nouvelle.actions()).containsExactly(Action.COSIGNER);
        assertThat(nouvelle.circuit().etapes().get(0).obtenues()).isZero();
    }

    @Alors("le circuit du plan compte {int} étape confiée à {string}")
    public void circuit(int etapes, String groupe) {
        assertThat(vue.circuit().etapes()).hasSize(etapes)
                .allSatisfy(etape -> assertThat(etape.groupe().code()).isEqualTo(groupe));
    }

    @Alors("la publication est refusée sous la clé {string}")
    public void cle(String cle) {
        assertThat(((RefusMotive) refus).motif().orElseThrow().cle()).isEqualTo(cle);
    }

    private void tenter(Supplier<VueDuDocument> geste) {
        refus = null;
        try {
            vue = geste.get();
        } catch (RuntimeException refuse) {
            refus = refuse;
        }
    }
}
