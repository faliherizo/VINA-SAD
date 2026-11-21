package ca.vinaitsolution.telesoin.domain.bdd.exercice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.exercice.ChampDExerciceNonAutorise;
import ca.vinaitsolution.telesoin.domain.exercice.ChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.RegleDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plan.CiblageDuTypeDePlan;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Plans et mesures sous les règles de consignation, types de plan ciblés » (US-421 et US-404, lot
 * D3, CP-01 à CP-07). Les champs d'exercice sont des identifiants opaques nommés par l'essai.
 */
public class EtapesDeLaConsignationDesPlansEtDesMesures {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantValeur PTI = new IdentifiantValeur(UUID.randomUUID());
    private static final SignatureDeVersion ADMIN =
            new SignatureDeVersion("admin.bdd", Instant.parse("2026-11-21T12:00:00Z"));
    private static final Map<String, IdentifiantValeur> CHAMPS = Map.of(
            "INFIRMIERE", new IdentifiantValeur(UUID.randomUUID()),
            "TRAVAIL_SOCIAL", new IdentifiantValeur(UUID.randomUUID()));

    private RegleDeConsignation regle;
    private RegleDeConsignation reglePourLaMesure;
    private Throwable refus;
    private boolean ouvertes;
    private CiblageDuTypeDePlan ciblage;
    private SituationDeSaisie situation;

    @Etantdonné("aucune règle définie pour un type de plan ni pour un paramètre")
    public void aucuneRegle() {
        regle = RegleDeConsignation.parDefaut(ICI, NatureDeConsignation.TYPE_DE_PLAN, PTI.valeur().toString());
        reglePourLaMesure = RegleDeConsignation.parDefaut(ICI, NatureDeConsignation.PARAMETRE_DE_MESURE, "GLYCEMIE");
    }

    @Quand("un compte sans champ d'exercice rédige ce plan puis saisit ce paramètre")
    public void sansChamp() {
        ouvertes = regle.estOuverteA(ChampsDExercice.aucun()) && reglePourLaMesure.estOuverteA(ChampsDExercice.aucun());
    }

    @Alors("les deux lui sont ouverts")
    public void ouverts() {
        assertThat(ouvertes).isTrue();
    }

    @Etantdonné("une règle de nature {string} réservée au champ {string}")
    public void reservee(String nature, String champ) {
        regle = new RegleDeConsignation(ICI, NatureDeConsignation.valueOf(nature), "REFERENCE",
                Set.of(CHAMPS.get(champ)), true, Optional.of(ADMIN));
    }

    @Quand("un compte du champ {string} veut consigner cette information")
    public void consigner(String champ) {
        refus = catchThrowable(() -> regle.exigerOuverteA(new ChampsDExercice(Set.of(CHAMPS.get(champ)))));
    }

    @Alors("la consignation lui est {word}, avec le geste {string}")
    public void decision(String decision, String geste) {
        assertThat(regle.nature().geste()).isEqualTo(geste);
        if ("ouverte".equals(decision)) {
            assertThat(refus).isNull();
        } else {
            assertThat(refus).isInstanceOf(ChampDExerciceNonAutorise.class)
                    .hasMessageContaining("ne vous permet pas de " + geste);
        }
    }

    @Etantdonné("un type de plan sans ciblage")
    public void sansCiblage() {
        ciblage = CiblageDuTypeDePlan.universel(ICI, PTI);
    }

    @Quand("la situation de rédaction est inconnue")
    public void situationInconnue() {
        situation = SituationDeSaisie.inconnue();
    }

    @Etantdonné("un type de plan ciblé sur la profession {string} et le contexte {string}")
    public void cible(String profession, String contexte) {
        ciblage = new CiblageDuTypeDePlan(ICI, PTI, new Applicabilite(Set.of(profession), Set.of(), Set.of(),
                Set.of(), Set.of(), Set.of(contexte)), Optional.of(ADMIN));
    }

    @Quand("une personne de profession {string} rédige sans contexte déclaré")
    public void sansContexte(String profession) {
        situation = new SituationDeSaisie(Optional.of(profession), Set.of(), Set.of(), Set.of(), Optional.empty(),
                Optional.empty());
    }

    @Quand("une personne de profession {string} rédige dans le contexte {string}")
    public void dansLeContexte(String profession, String contexte) {
        situation = new SituationDeSaisie(Optional.of(profession), Set.of(), Set.of(), Set.of(), Optional.empty(),
                Optional.of(contexte));
    }

    @Alors("le type est proposé")
    public void propose() {
        assertThat(ciblage.motifsDeNonApplicabilite(situation)).isEmpty();
    }

    @Alors("le type n'est pas proposé, pour les motifs {string} et {string}")
    public void nonPropose(String premier, String second) {
        assertThat(ciblage.motifsDeNonApplicabilite(situation)).isEqualTo(List.of(premier, second));
    }

    @Alors("l'ouverture d'un plan de ce type est refusée")
    public void ouvertureRefusee() {
        assertThat(catchThrowable(() -> ciblage.exigerApplicableA(situation))).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("n'est pas proposé dans cette situation");
    }
}
