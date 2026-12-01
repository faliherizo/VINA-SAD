package ca.vinaitsolution.telesoin.application.signature;

import static ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures.ADMINISTRATRICE;
import static ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures.AUJOURD_HUI;
import static ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures.AUTRICE;
import static ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures.CHEFFE;
import static ca.vinaitsolution.telesoin.application.signature.MondeDesSignatures.SUPERVISEUR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.signature.ConfigurerLesSignatures.NouvelleEtape;
import ca.vinaitsolution.telesoin.application.signature.ConfigurerLesSignatures.NouvelleRegle;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.Action;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.EtatDeLEtape;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDeLaDeclinaison;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDesRegles;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDuDocument;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDuType;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueEtapeDuCircuit;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RefusMotive;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.EtatDeSignature;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Addenda 1 Q18 et Q25 — circuit de signatures par groupes ordonnés, cas d'utilisation (ADR-0173)")
class CircuitDeSignatureApplicationTest {

    private final MondeDesSignatures monde = new MondeDesSignatures();
    private final ContexteAutorisation leblanc = monde.superviseur("sup.leblanc");
    private final String soins = monde.equipe("Équipe de soins à domicile", "chef.cote");

    private static NouvelleEtape cosignature(String role, int nombre) {
        return new NouvelleEtape(Etape.COSIGNATURE, "ROLE", role, nombre);
    }

    private NouvelleEtape approbationParLEquipe() {
        return new NouvelleEtape(Etape.APPROBATION, "EQUIPE", soins, 1);
    }

    /** Publie le circuit propre à ce type de plan : deux cosignatures de la supervision, puis l'équipe de soins. */
    private VueDesRegles circuitDuType(String typeDePlan) {
        return monde.configurer.publier(ADMINISTRATRICE, new NouvelleRegle("version-de-plan",
                monde.typeDePlan(typeDePlan).toString(), AUJOURD_HUI, true, null, null,
                List.of(cosignature("SUPERVISION", 2), approbationParLEquipe()), "Matrice " + typeDePlan));
    }

    private static String cle(Throwable refus) {
        return ((RefusMotive) refus).motif().orElseThrow().cle();
    }

    @Nested
    @DisplayName("la matrice de l'établissement")
    class LaMatrice {

        @Test
        @DisplayName("chaque type de plan du référentiel est une case; les équipes actives sont proposées")
        void cases() {
            VueDesRegles vue = monde.configurer.regles(ADMINISTRATRICE);
            VueDuType plans = vue.types().stream().filter(type -> type.code().equals("version-de-plan")).findFirst()
                    .orElseThrow();
            assertThat(plans.declinaisons()).extracting(VueDeLaDeclinaison::libelle)
                    .contains("Plan thérapeutique infirmier (PTI)", "Plan d'intervention (PI)",
                            "Plan de services individualisé (PSI)");
            assertThat(plans.declinaisons()).allSatisfy(declinaison -> {
                assertThat(declinaison.enVigueur()).isNull();
                assertThat(declinaison.active()).isTrue();
            });
            assertThat(vue.types()).filteredOn(type -> type.code().equals("fiche-de-formulaire"))
                    .singleElement().satisfies(fiche -> assertThat(fiche.declinaisons()).isEmpty());
            assertThat(vue.equipes()).singleElement().satisfies(equipe -> {
                assertThat(equipe.code()).isEqualTo(soins);
                assertThat(equipe.libelle()).isEqualTo("Équipe de soins à domicile");
            });
        }

        @Test
        @DisplayName("publier un circuit pour un type de plan ajoute une version à sa case, étapes dans l'ordre")
        void publier() {
            VueDuType plans = circuitDuType("PSI").types().stream()
                    .filter(type -> type.code().equals("version-de-plan")).findFirst().orElseThrow();
            VueDeLaDeclinaison psi = plans.declinaisons().stream()
                    .filter(declinaison -> declinaison.code().equals(monde.typeDePlan("PSI").toString()))
                    .findFirst().orElseThrow();
            assertThat(psi.versions()).hasSize(1);
            assertThat(psi.enVigueur().declinaison()).isEqualTo(psi.code());
            assertThat(psi.enVigueur().etapes()).satisfiesExactly(
                    premiere -> {
                        assertThat(premiere.rang()).isEqualTo(1);
                        assertThat(premiere.groupe().libelle()).isEqualTo("Supervision clinique");
                        assertThat(premiere.signaturesRequises()).isEqualTo(2);
                    },
                    seconde -> {
                        assertThat(seconde.nature()).isEqualTo(Etape.APPROBATION);
                        assertThat(seconde.groupe().nature()).isEqualTo("EQUIPE");
                        assertThat(seconde.groupe().libelle()).isEqualTo("Équipe de soins à domicile");
                    });
            assertThat(psi.enVigueur().cosignataire().code()).isEqualTo("SUPERVISION");
            assertThat(psi.enVigueur().approbateur()).isNull();
            assertThat(plans.enVigueur()).as("la règle générale du type ne change pas").isNull();
        }

        @Test
        @DisplayName("la forme d'avant la matrice se publie encore, comme règle générale d'un circuit équivalent")
        void formeClassique() {
            monde.regle("version-de-plan", null, "SUPERVISION");
            VueDuType plans = monde.configurer.regles(ADMINISTRATRICE).types().stream()
                    .filter(type -> type.code().equals("version-de-plan")).findFirst().orElseThrow();
            assertThat(plans.enVigueur().declinaison()).isEqualTo("*");
            assertThat(plans.enVigueur().etapes()).singleElement().satisfies(etape -> {
                assertThat(etape.rang()).isEqualTo(1);
                assertThat(etape.nature()).isEqualTo(Etape.APPROBATION);
                assertThat(etape.groupe().code()).isEqualTo("SUPERVISION");
            });
        }

        @Test
        @DisplayName("une déclinaison inconnue, un groupe inactif ou une nature de groupe inconnue sont refusés sous clé")
        void refus() {
            String plan = "version-de-plan";
            assertThatThrownBy(() -> monde.configurer.publier(ADMINISTRATRICE, new NouvelleRegle(plan,
                    "00000000-0000-0000-0000-00000000dead", AUJOURD_HUI, true, null, null, List.of(), "m")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .satisfies(refus -> assertThat(cle(refus)).isEqualTo("refus.application.signature.circuit.declinaison-inconnue"));
            assertThatThrownBy(() -> monde.configurer.publier(ADMINISTRATRICE, new NouvelleRegle(plan, "*", AUJOURD_HUI,
                    true, null, null, List.of(cosignature("ANCIEN", 1)), "m")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .satisfies(refus -> assertThat(cle(refus)).isEqualTo("refus.application.signature.circuit.groupe-inactif"));
            assertThatThrownBy(() -> monde.configurer.publier(ADMINISTRATRICE, new NouvelleRegle(plan, null, AUJOURD_HUI,
                    true, null, null, List.of(new NouvelleEtape(Etape.APPROBATION, "EQUIPE",
                            "00000000-0000-0000-0000-000000000abc", 1)), "m")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("étape 1");
            assertThatThrownBy(() -> monde.configurer.publier(ADMINISTRATRICE, new NouvelleRegle(plan, " ", AUJOURD_HUI,
                    true, null, null, List.of(new NouvelleEtape(Etape.APPROBATION, "PERSONNE", "X", 1)), "m")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .satisfies(refus -> assertThat(cle(refus)).isEqualTo("refus.application.signature.circuit.nature-de-groupe"));
            assertThatThrownBy(() -> monde.configurer.publier(SUPERVISEUR, new NouvelleRegle(plan, null, AUJOURD_HUI,
                    true, null, null, List.of(), "m"))).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("le circuit d'une version de plan")
    class LeCircuit {

        @Test
        @DisplayName("la version de plan suit le circuit de son type de plan, étape par étape, jusqu'à signée")
        void parcours() {
            circuitDuType("PTI");
            VueDuDocument avant = monde.signer.consulter(AUTRICE, monde.usager, monde.duPlan());
            assertThat(avant.etat()).isEqualTo(EtatDeSignature.A_SIGNER);
            assertThat(avant.circuit().etapes()).extracting(VueEtapeDuCircuit::etat)
                    .containsExactly(EtatDeLEtape.A_VENIR, EtatDeLEtape.A_VENIR);

            monde.signer.signer(AUTRICE, monde.usager, monde.duPlan());
            VueDuDocument uneFois = monde.signer.cosigner(SUPERVISEUR, monde.usager, monde.duPlan());
            assertThat(uneFois.etat()).isEqualTo(EtatDeSignature.EN_ATTENTE_DE_COSIGNATURE);
            assertThat(uneFois.circuit().etapes().get(0)).satisfies(etape -> {
                assertThat(etape.obtenues()).isEqualTo(1);
                assertThat(etape.etat()).isEqualTo(EtatDeLEtape.OUVERTE);
            });
            assertThat(monde.signer.consulter(SUPERVISEUR, monde.usager, monde.duPlan()).actions())
                    .as("une même personne ne compte qu'une fois").isEmpty();
            assertThat(monde.signer.consulter(leblanc, monde.usager, monde.duPlan()).actions())
                    .containsExactly(Action.COSIGNER);
            assertThat(monde.file.aTraiter(CHEFFE)).as("l'approbation attend la fin des cosignatures").isEmpty();

            monde.signer.cosigner(leblanc, monde.usager, monde.duPlan());
            assertThat(monde.file.aTraiter(CHEFFE)).singleElement().satisfies(item -> {
                assertThat(item.rang()).isEqualTo(2);
                assertThat(item.etape()).isEqualTo(Etape.APPROBATION);
                assertThat(item.role().libelle()).isEqualTo("Équipe de soins à domicile");
            });
            VueDuDocument signe = monde.signer.approuver(CHEFFE, monde.usager, monde.duPlan());
            assertThat(signe.etat()).isEqualTo(EtatDeSignature.SIGNE);
            assertThat(signe.circuit().etapes()).extracting(VueEtapeDuCircuit::etat)
                    .containsExactly(EtatDeLEtape.FAITE, EtatDeLEtape.FAITE);
            assertThat(signe.actes()).extracting(VuesDesSignatures.VueActe::rang).containsExactly(0, 1, 1, 2);
            assertThat(signe.regle().etapes()).hasSize(2);
        }

        @Test
        @DisplayName("la règle d'un autre type de plan ne s'applique pas : la règle générale vaut pour les autres")
        void autreTypeDePlan() {
            circuitDuType("PSI");
            monde.regle("version-de-plan", "SUPERVISION", null);
            VueDuDocument signe = monde.signer.signer(AUTRICE, monde.usager, monde.duPlan());
            assertThat(signe.regle().declinaison()).isNull();
            assertThat(signe.circuit().etapes()).singleElement().satisfies(etape -> {
                assertThat(etape.signaturesRequises()).isEqualTo(1);
                assertThat(etape.groupe().code()).isEqualTo("SUPERVISION");
            });
        }

        @Test
        @DisplayName("un refus interrompt le circuit : les étapes restantes le disent")
        void refusInterrompt() {
            circuitDuType("PTI");
            monde.signer.signer(AUTRICE, monde.usager, monde.duPlan());
            VueDuDocument refuse = monde.signer.refuser(SUPERVISEUR, monde.usager, monde.duPlan(), Etape.COSIGNATURE,
                    "Retour : objectif à préciser");
            assertThat(refuse.etat()).isEqualTo(EtatDeSignature.REFUSE);
            assertThat(refuse.circuit().etapes()).extracting(VueEtapeDuCircuit::etat)
                    .containsExactly(EtatDeLEtape.INTERROMPUE, EtatDeLEtape.INTERROMPUE);
            assertThat(refuse.actes()).extracting(VuesDesSignatures.VueActe::rang).containsExactly(0, 1);
        }

        @Test
        @DisplayName("une nouvelle version remet le circuit à zéro : l'ancienne n'attend plus personne")
        void nouvelleVersion() {
            circuitDuType("PTI");
            monde.signer.signer(AUTRICE, monde.usager, monde.duPlan());
            monde.signer.cosigner(SUPERVISEUR, monde.usager, monde.duPlan());
            monde.reviser();

            VueDuDocument ancienne = monde.signer.consulter(leblanc, monde.usager, monde.duPlan());
            assertThat(ancienne.circuit().remplace()).isTrue();
            assertThat(ancienne.actions()).isEmpty();
            assertThat(ancienne.circuit().etapes()).extracting(VueEtapeDuCircuit::etat)
                    .containsExactly(EtatDeLEtape.INTERROMPUE, EtatDeLEtape.INTERROMPUE);
            assertThat(monde.file.aTraiter(leblanc)).isEmpty();
            assertThatThrownBy(() -> monde.signer.cosigner(leblanc, monde.usager, monde.duPlan()))
                    .isInstanceOf(ActeDeSignatureEnConflit.class).hasMessageContaining("plus récente");
            assertThatThrownBy(() -> monde.signer.refuser(leblanc, monde.usager, monde.duPlan(), Etape.COSIGNATURE,
                    "m")).isInstanceOf(ActeDeSignatureEnConflit.class);

            assertThat(monde.signer.consulter(AUTRICE, monde.usager, monde.duPlanRevise()).circuit().remplace())
                    .isFalse();
            monde.signer.signer(AUTRICE, monde.usager, monde.duPlanRevise());
            VueDuDocument nouvelle = monde.signer.consulter(SUPERVISEUR, monde.usager, monde.duPlanRevise());
            assertThat(nouvelle.circuit().etapes().get(0).obtenues()).as("rien n'est reporté").isZero();
            assertThat(nouvelle.actions()).containsExactly(Action.COSIGNER);
        }

        @Test
        @DisplayName("une version remplacée avant toute signature montre son circuit interrompu")
        void remplaceeAvantSignature() {
            circuitDuType("PTI");
            monde.reviser();
            VueDuDocument ancienne = monde.signer.consulter(AUTRICE, monde.usager, monde.duPlan());
            assertThat(ancienne.circuit().remplace()).isTrue();
            assertThat(ancienne.circuit().etapes()).extracting(VueEtapeDuCircuit::etat)
                    .containsOnly(EtatDeLEtape.INTERROMPUE);
        }
    }
}
