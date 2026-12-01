package ca.vinaitsolution.telesoin.domain.bdd.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plan.ElementDuPlan;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.SituationDeLaVersion;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.plan.VersionDuPlan;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Étapes de « La version du plan remise à l'usager » (US-563, CE-01 à CE-05, ADR-0179). Les identifiants sont fixes :
 * le domaine n'en tire aucun.
 */
public class EtapesDeLaVersionRemiseALUsager {

    private static final IdentifiantValeur PTI = new IdentifiantValeur(new UUID(563, 1));
    private static final TypeDePlan TYPE = new TypeDePlan(PTI, "PTI", true,
            new TypeDePlan.Caracteres(false, false, Optional.empty()));
    private static final Map<SituationDeLaVersion, String> EN_MOTS = Map.of(SituationDeLaVersion.EN_VIGUEUR,
            "en vigueur", SituationDeLaVersion.REMPLACEE, "remplacée", SituationDeLaVersion.A_VENIR, "à venir");

    private PlanDIntervention plan;
    private LocalDate jour;
    private VersionDuPlan remise;
    private Throwable refus;

    private static PlanDIntervention.Contenu contenu(String enVigueurLe, String motif) {
        return new PlanDIntervention.Contenu(LocalDate.parse(enVigueurLe), motif, List.of(new ElementDuPlan(
                new UUID(563, 2), new ElementDuPlan.Intention("Plaie au talon", Optional.empty(), "Cicatrisation",
                "Pansement aux deux jours"), List.of(), new ElementDuPlan.Suivi(Optional.empty(),
                new ElementDuPlan.Resultats(Optional.empty(), Optional.empty()), EtatDeLElement.ACTIF,
                Optional.empty()))));
    }

    private static PlanDIntervention.Auteur auteur() {
        return new PlanDIntervention.Auteur("inf.tremblay", Instant.parse("2027-02-20T15:00:00Z"));
    }

    @Etantdonné("un PTI dont les versions 1, 2 et 3 entrent en vigueur le {word}, le {word} et le {word}")
    public void troisVersions(String premiere, String deuxieme, String troisieme) {
        plan = PlanDIntervention.ouvrir(new PlanDIntervention.EnteteDuPlan(new UUID(563, 3),
                new IdentifiantEtablissement("SQ-GIM"), new IdentifiantUsager(new UUID(563, 4)),
                new PlanDIntervention.Designation(PTI, "PTI de Mme Tremblay", Optional.empty())), TYPE,
                contenu(premiere, null), auteur());
        plan.reviser(TYPE, 1, contenu(deuxieme, "Bilan de la semaine"), auteur());
        plan.reviser(TYPE, 2, contenu(troisieme, "Bilan du mois"), auteur());
    }

    @Quand("on remet le plan le {word}, sans désigner de version")
    public void remettreParDefaut(String le) {
        remettre(Optional.empty(), le);
    }

    @Quand("on remet la version {int} du plan le {word}")
    public void remettreLaVersion(int numero, String le) {
        remettre(Optional.of(numero), le);
    }

    private void remettre(Optional<Integer> numero, String le) {
        jour = LocalDate.parse(le);
        refus = catchThrowable(() -> remise = plan.versionARemettre(numero, jour));
    }

    @Alors("la version remise est la {int}, {string}")
    public void versionRemise(int numero, String situation) {
        assertThat(refus).isNull();
        assertThat(remise.numero()).isEqualTo(numero);
        assertThat(EN_MOTS.get(plan.situation(remise, jour))).isEqualTo(situation);
    }

    @Alors("la remise est refusée : {string}")
    public void refusee(String message) {
        assertThat(refus).hasMessage(message);
    }
}
