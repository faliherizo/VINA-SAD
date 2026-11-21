package ca.vinaitsolution.telesoin.application.bdd.exercice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai;
import ca.vinaitsolution.telesoin.application.exercice.AdministrerLaConsignation;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueTypePropose;
import ca.vinaitsolution.telesoin.domain.exercice.ChampDExerciceNonAutorise;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Plans et mesures sous les règles de consignation, types de plan ciblés » (US-421 et US-404, lot
 * D3, CP-01 à CP-08), sur le banc {@link ConsignationDEssai} : doubles en mémoire, horloge fixe.
 */
public class EtapesDeLaConsignationDesPlansEtDesMesures {

    private ConsignationDEssai banc;
    private UUID plan;
    private Throwable refus;
    private List<VueTypePropose> proposes;

    @Etantdonné("un établissement dont l'infirmière et la travailleuse sociale ont leur champ d'exercice reconnu")
    public void banc() {
        banc = new ConsignationDEssai().avecLesChampsAttribues();
    }

    @Etantdonné("l'administration a réservé le type de plan {string} au champ {string}")
    public void reserverLeType(String type, String champ) {
        banc.reserver(NatureDeConsignation.TYPE_DE_PLAN, banc.typeDePlan(type).toString(), champ);
    }

    @Etantdonné("l'administration a réservé le paramètre {string} au champ {string}")
    public void reserverLeParametre(String parametre, String champ) {
        banc.reserver(NatureDeConsignation.PARAMETRE_DE_MESURE, parametre, champ);
    }

    @Etantdonné("la travailleuse sociale a ouvert un plan de type {string}")
    public void planOuvert(String type) {
        plan = banc.ouvrirUnPlan(banc.travailleuseSociale, type, null);
    }

    @Etantdonné("le pilotage a ciblé le type de plan {string} sur la profession {string}")
    public void cible(String type, String profession) {
        banc.cibler.cibler(banc.pilotage, banc.typeDePlan(type), professions(profession));
    }

    @Etantdonné("la personne qui rédige a la profession {string}")
    public void situer(String profession) {
        banc.situer(profession, null);
    }

    @Quand("la travailleuse sociale ouvre un plan de type {string}")
    public void ouvrir(String type) {
        refus = catchThrowable(() -> plan = banc.ouvrirUnPlan(banc.travailleuseSociale, type, null));
    }

    @Quand("la travailleuse sociale révise ce plan")
    public void travailleuseRevise() {
        refus = catchThrowable(() -> banc.reviserLePlan(banc.travailleuseSociale, plan));
    }

    @Quand("l'infirmière révise ce plan")
    public void infirmiereRevise() {
        refus = catchThrowable(() -> banc.reviserLePlan(banc.infirmiere, plan));
    }

    @Quand("la travailleuse sociale demande les types de plan proposés")
    public void typesProposes() {
        proposes = banc.rediger.typesProposes(banc.travailleuseSociale, banc.rita.identifiant(), null);
    }

    @Quand("la travailleuse sociale saisit une glycémie pour l'usagère")
    public void travailleuseSaisit() {
        saisir(banc.travailleuseSociale);
    }

    @Quand("l'infirmière saisit une glycémie pour l'usagère")
    public void infirmiereSaisit() {
        saisir(banc.infirmiere);
    }

    @Quand("l'administration réserve le formulaire {string} au champ {string}")
    public void reserverLeFormulaire(String code, String champ) {
        refus = catchThrowable(() -> banc.administrer.definir(banc.administration,
                new AdministrerLaConsignation.Definition(NatureDeConsignation.FICHE_DE_FORMULAIRE, code,
                        Set.of(banc.profession(champ)), true)));
    }

    @Quand("le pilotage cible le type de plan {string} sur la profession {string}")
    public void ciblerInconnu(String type, String profession) {
        refus = catchThrowable(() -> banc.cibler.cibler(banc.pilotage, banc.typeDePlan(type), professions(profession)));
    }

    @Alors("le plan est ouvert")
    public void planEstOuvert() {
        assertThat(refus).isNull();
        assertThat(banc.plans.parIdentifiant(ConsignationDEssai.ICI, plan)).isPresent();
    }

    @Alors("la rédaction est refusée avec le geste {string}")
    public void refusee(String geste) {
        assertThat(refus).isInstanceOf(ChampDExerciceNonAutorise.class)
                .hasMessageContaining("ne vous permet pas de " + geste);
    }

    @Alors("aucun plan n'est ouvert")
    public void aucunPlan() {
        assertThat(banc.plans.deLUsager(ConsignationDEssai.ICI, banc.rita.identifiant())).isEmpty();
    }

    @Alors("le plan compte {int} versions")
    public void versions(int nombre) {
        assertThat(refus).isNull();
        assertThat(banc.plans.parIdentifiant(ConsignationDEssai.ICI, plan).orElseThrow().derniere().numero())
                .isEqualTo(nombre);
    }

    @Alors("le type {string} ne lui est pas proposé, pour le motif {string}")
    public void nonPropose(String type, String motif) {
        assertThat(proposes).filteredOn(propose -> !propose.propose()).singleElement().satisfies(propose -> {
            assertThat(propose.type().identifiant()).isEqualTo(banc.typeDePlan(type).toString());
            assertThat(propose.motifs()).containsExactly(motif);
        });
    }

    @Alors("aucune mesure n'est enregistrée")
    public void aucuneMesure() {
        assertThat(banc.mesures.contenu).isEmpty();
    }

    @Alors("{int} mesure est enregistrée")
    public void mesures(int nombre) {
        assertThat(refus).isNull();
        assertThat(banc.mesures.contenu).hasSize(nombre);
    }

    @Alors("la règle est refusée : {string}")
    public void regleRefusee(String raison) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(raison);
    }

    @Alors("l'ouverture est refusée : {string}")
    public void ouvertureRefusee(String raison) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(raison);
    }

    @Alors("le ciblage est refusé : {string}")
    public void ciblageRefuse(String raison) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(raison);
    }

    private void saisir(ContexteAutorisation qui) {
        refus = catchThrowable(() -> banc.saisirUneGlycemie(qui));
    }

    private static Applicabilite professions(String profession) {
        return new Applicabilite(Set.of(profession), Set.of(), Set.of(), Set.of(), Set.of(), Set.of());
    }
}
