package ca.vinaitsolution.telesoin.application.exercice;

import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.GRILLE;
import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.HORLOGE;
import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.MAINTENANT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai;
import ca.vinaitsolution.telesoin.application.exercice.CatalogueDeConsignation.ReferenceConsignable;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueCiblage;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueCiblages;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueTypePropose;
import ca.vinaitsolution.telesoin.domain.exercice.ChampDExerciceNonAutorise;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Devis 4.1 et 4.9 (US-421, US-404, ADR-0056) : plans d'intervention et mesures sous les règles de consignation, codes
 * de règle vérifiés contre leur catalogue, types de plan ciblés — sur doubles en mémoire.
 */
@DisplayName("Consignation des plans et des mesures, ciblage des types de plan — cas d'utilisation")
class ConsignationDesPlansEtDesMesuresApplicationTest {

    private final ConsignationDEssai banc = new ConsignationDEssai().avecLesChampsAttribues();

    private AdministrerLaConsignation.VueRegle definir(NatureDeConsignation nature, String reference) {
        return banc.administrer.definir(banc.administration,
                new AdministrerLaConsignation.Definition(nature, reference, Set.of(), true));
    }

    private static Applicabilite professions(String... codes) {
        return new Applicabilite(Set.of(codes), Set.of(), Set.of(), Set.of(), Set.of(), Set.of());
    }

    @Nested
    @DisplayName("Catalogues des règles")
    class Catalogues {

        @Test
        @DisplayName("les références offertes couvrent les quatre catégories, dans l'ordre des natures")
        void references() {
            List<ReferenceConsignable> references = banc.administrer.references(banc.administration);

            assertThat(references).extracting(ReferenceConsignable::nature).containsSubsequence(
                    NatureDeConsignation.TYPE_DE_NOTE, NatureDeConsignation.FICHE_DE_FORMULAIRE,
                    NatureDeConsignation.TYPE_DE_PLAN, NatureDeConsignation.PARAMETRE_DE_MESURE);
            assertThat(references).filteredOn(reference -> reference.nature() == NatureDeConsignation.FICHE_DE_FORMULAIRE)
                    .singleElement().satisfies(formulaire -> {
                        assertThat(formulaire.reference()).isEqualTo(GRILLE);
                        assertThat(formulaire.libelle()).isEqualTo("Grille de risque de chute");
                        assertThat(formulaire.actif()).isTrue();
                    });
            assertThat(references).filteredOn(reference -> reference.nature() == NatureDeConsignation.TYPE_DE_PLAN)
                    .extracting(ReferenceConsignable::reference).contains(banc.typeDePlan("PTI").toString());
            assertThat(references).contains(new ReferenceConsignable(NatureDeConsignation.PARAMETRE_DE_MESURE,
                    "GLYCEMIE", "Glycémie capillaire", true));
            assertThatThrownBy(() -> banc.administrer.references(banc.infirmiere)).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("un code de formulaire absent du catalogue, ou destiné à l'usager, est refusé en clair")
        void formulaireVerifie() {
            banc.formulaires.versions.add(new VersionQuestionnaire("AUTO-SOINS", 1, "Questionnaire d'auto-soins",
                    List.of(Question.ouiNon("OK", "Tout va bien?", true)), List.of(), Instant.EPOCH, Destination.USAGER));

            assertThatThrownBy(() -> definir(NatureDeConsignation.FICHE_DE_FORMULAIRE, "GRILLE-CHUT"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Le formulaire « GRILLE-CHUT » n'existe pas au catalogue des formulaires cliniques en "
                            + "vigueur de l'établissement : publiez-le, ou vérifiez son code.");
            assertThatThrownBy(() -> definir(NatureDeConsignation.FICHE_DE_FORMULAIRE, "auto-soins"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("« AUTO-SOINS »");
            assertThat(definir(NatureDeConsignation.FICHE_DE_FORMULAIRE, " grille-chute ").reference()).isEqualTo(GRILLE);
        }

        @Test
        @DisplayName("un type de plan ou un paramètre inconnus sont refusés; un type désactivé se règle encore")
        void typesEtParametresVerifies() {
            assertThatThrownBy(() -> definir(NatureDeConsignation.TYPE_DE_PLAN, UUID.randomUUID().toString()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("« type-de-plan »");
            assertThatThrownBy(() -> definir(NatureDeConsignation.TYPE_DE_PLAN, "PTI"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("identifiant");
            assertThatThrownBy(() -> definir(NatureDeConsignation.PARAMETRE_DE_MESURE, "CHOLESTEROL"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("« CHOLESTEROL » n'est pas un paramètre mesuré par la plateforme.");
            assertThat(definir(NatureDeConsignation.PARAMETRE_DE_MESURE, " glycemie ").reference()).isEqualTo("GLYCEMIE");

            banc.referentiels.desactiver(ICI, TypeDePlan.REFERENTIEL, banc.typeDePlan("PI"));
            assertThat(definir(NatureDeConsignation.TYPE_DE_PLAN, banc.typeDePlan("PI").toString()).reference())
                    .isEqualTo(banc.typeDePlan("PI").toString());
        }

        @Test
        @DisplayName("une catégorie qu'aucun module en service n'offre ne se règle pas")
        void natureSansCatalogue() {
            AdministrerLaConsignation sansCatalogue = new AdministrerLaConsignation(new AdministrerLaConsignation.Ports(
                    banc.regles, banc.champs, banc.comptes), banc.referentiels.consultation(), List.of(), HORLOGE);

            assertThat(sansCatalogue.references(banc.administration)).isEmpty();
            assertThatThrownBy(() -> sansCatalogue.definir(banc.administration, new AdministrerLaConsignation.Definition(
                    NatureDeConsignation.PARAMETRE_DE_MESURE, "GLYCEMIE", Set.of(), true)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Aucun module en service");
        }
    }

    @Nested
    @DisplayName("Plans d'intervention (critère 4.1)")
    class Plans {

        @Test
        @DisplayName("sans règle, tout intervenant rédige tout type de plan, comme avant")
        void sansRegle() {
            UUID plan = banc.ouvrirUnPlan(banc.travailleuseSociale, "PTI", null);

            assertThat(banc.reviserLePlan(banc.travailleuseSociale, plan)).isEqualTo(2);
            assertThat(banc.rediger.typesProposes(banc.travailleuseSociale, banc.rita.identifiant(), null))
                    .allSatisfy(type -> assertThat(type.propose()).isTrue());
        }

        @Test
        @DisplayName("un type réservé s'ouvre et se révise par le champ autorisé, et seulement par lui")
        void typeReserve() {
            UUID plan = banc.ouvrirUnPlan(banc.travailleuseSociale, "PTI", null);
            banc.reserver(NatureDeConsignation.TYPE_DE_PLAN, banc.typeDePlan("PTI").toString(), "INFIRMIERE");

            assertThatThrownBy(() -> banc.ouvrirUnPlan(banc.travailleuseSociale, "PTI", null))
                    .isInstanceOf(ChampDExerciceNonAutorise.class)
                    .hasMessageContaining("rédiger ce type de plan d'intervention");
            assertThatThrownBy(() -> banc.reviserLePlan(banc.travailleuseSociale, plan))
                    .isInstanceOf(ChampDExerciceNonAutorise.class);
            assertThat(banc.reviserLePlan(banc.infirmiere, plan)).isEqualTo(2);
            assertThatCode(() -> banc.ouvrirUnPlan(banc.infirmiere, "PTI", null)).doesNotThrowAnyException();
            assertThat(banc.plans.deLUsager(ICI, banc.rita.identifiant())).hasSize(2);
        }

        @Test
        @DisplayName("les types proposés disent, pour chacun, pourquoi il ne l'est pas")
        void typesProposes() {
            banc.reserver(NatureDeConsignation.TYPE_DE_PLAN, banc.typeDePlan("PTI").toString(), "INFIRMIERE");

            List<VueTypePropose> types = banc.rediger.typesProposes(banc.travailleuseSociale, banc.rita.identifiant(),
                    null);

            assertThat(types).filteredOn(type -> !type.propose()).singleElement().satisfies(pti -> {
                assertThat(pti.type().identifiant()).isEqualTo(banc.typeDePlan("PTI").toString());
                assertThat(pti.motifs()).containsExactly("réservé par l'établissement à d'autres champs d'exercice");
            });
            assertThat(banc.rediger.typesProposes(banc.infirmiere, banc.rita.identifiant(), null))
                    .allSatisfy(type -> assertThat(type.propose()).isTrue());
        }
    }

    @Nested
    @DisplayName("Ciblage des types de plan (critère 4.9)")
    class Ciblage {

        @Test
        @DisplayName("un type ciblé n'est proposé, ni ne s'ouvre, hors de sa profession et de son contexte")
        void cible() {
            banc.cibler.cibler(banc.pilotage, banc.typeDePlan("PI"), new Applicabilite(Set.of("INFIRMIERE"), Set.of(),
                    Set.of(), Set.of(), Set.of(), Set.of("DOMICILE")));
            banc.situer("TRAVAILLEUR_SOCIAL", null);

            assertThat(banc.rediger.typesProposes(banc.travailleuseSociale, banc.rita.identifiant(), null))
                    .filteredOn(type -> !type.propose()).singleElement()
                    .satisfies(pi -> assertThat(pi.motifs()).containsExactly("profession hors de : INFIRMIERE",
                            "contexte d'intervention hors de : DOMICILE"));
            assertThatThrownBy(() -> banc.ouvrirUnPlan(banc.travailleuseSociale, "PI", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("n'est pas proposé dans cette situation");

            banc.situer("INFIRMIERE", "DOMICILE");
            assertThatCode(() -> banc.ouvrirUnPlan(banc.infirmiere, "PI", "DOMICILE")).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("les ciblages se relisent par type, avec leur auteur; un ciblage vide rend le type à tous")
        void relire() {
            VueCiblage defini = banc.cibler.cibler(banc.pilotage, banc.typeDePlan("PTI"), professions("INFIRMIERE"));
            assertThat(defini.definiPar()).isEqualTo("pilote.essai");
            assertThat(defini.definiA()).isEqualTo(MAINTENANT);
            assertThat(defini.dimensions().get("professions")).containsExactly("INFIRMIERE");

            VueCiblages vue = banc.cibler.ciblages(banc.pilotage);
            assertThat(vue.dimensions()).containsKeys("professions", "roles", "services", "programmes", "territoires",
                    "contextes");
            assertThat(vue.types()).filteredOn(type -> type.type().equals(banc.typeDePlan("PTI").toString()))
                    .singleElement().satisfies(pti -> assertThat(pti.definiPar()).isEqualTo("pilote.essai"));
            assertThat(vue.types()).filteredOn(type -> type.definiPar() == null).isNotEmpty()
                    .allSatisfy(type -> assertThat(type.dimensions().values()).allSatisfy(codes ->
                            assertThat(codes).isEmpty()));

            banc.cibler.cibler(banc.pilotage, banc.typeDePlan("PTI"), Applicabilite.UNIVERSELLE);
            banc.situer("TRAVAILLEUR_SOCIAL", null);
            assertThat(banc.rediger.typesProposes(banc.travailleuseSociale, banc.rita.identifiant(), null))
                    .allSatisfy(type -> assertThat(type.propose()).isTrue());
        }

        @Test
        @DisplayName("un code inconnu, un type inconnu ou désactivé, un intervenant sans permission sont refusés")
        void refus() {
            assertThatThrownBy(() -> banc.cibler.cibler(banc.pilotage, banc.typeDePlan("PTI"), professions("PLOMBIER")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("PLOMBIER");
            banc.referentiels.desactiver(ICI, TypeDePlan.REFERENTIEL, banc.typeDePlan("PI"));
            assertThatThrownBy(() -> banc.cibler.cibler(banc.pilotage, banc.typeDePlan("PI"), Applicabilite.UNIVERSELLE))
                    .isInstanceOf(RuntimeException.class);
            assertThatThrownBy(() -> banc.cibler.ciblages(banc.infirmiere)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> banc.cibler.cibler(banc.infirmiere, banc.typeDePlan("PTI"),
                    Applicabilite.UNIVERSELLE)).isInstanceOf(AccesRefuse.class);
            assertThat(banc.ciblages.definitions).isEmpty();
        }
    }

    @Nested
    @DisplayName("Mesures saisies pour un usager (critère 4.1)")
    class Mesures {

        @Test
        @DisplayName("sans règle, l'intervenant saisit tout paramètre, comme avant")
        void sansRegle() {
            banc.saisirUneGlycemie(banc.travailleuseSociale);

            assertThat(banc.mesures.contenu).hasSize(1);
        }

        @Test
        @DisplayName("un paramètre réservé se saisit par le champ autorisé seulement")
        void parametreReserve() {
            banc.reserver(NatureDeConsignation.PARAMETRE_DE_MESURE, "GLYCEMIE", "INFIRMIERE");

            assertThatThrownBy(() -> banc.saisirUneGlycemie(banc.travailleuseSociale))
                    .isInstanceOf(ChampDExerciceNonAutorise.class)
                    .hasMessageContaining("saisir ce paramètre pour un usager");
            assertThat(banc.mesures.contenu).isEmpty();
            banc.saisirUneGlycemie(banc.infirmiere);
            assertThat(banc.mesures.contenu).hasSize(1);
        }
    }
}
