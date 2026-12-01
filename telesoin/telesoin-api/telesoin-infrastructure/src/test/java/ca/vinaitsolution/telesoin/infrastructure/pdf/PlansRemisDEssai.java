package ca.vinaitsolution.telesoin.infrastructure.pdf;

import ca.vinaitsolution.telesoin.application.plan.PlanARemettre;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.plan.SituationDeLaVersion;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

/** Des plans à remettre, pour les essais du document (ADR-0179). */
final class PlansRemisDEssai {

    static final ZonedDateTime REMIS_LE = ZonedDateTime.of(2027, 3, 16, 10, 30, 0, 0, ZoneId.of("America/Toronto"));

    private PlansRemisDEssai() {
    }

    static PlanARemettre plan(LangueDeLibelle langue, SituationDeLaVersion situation,
                              List<VuesDesPlans.VueElement> elements) {
        return new PlanARemettre(new PlanARemettre.Destinataire("Gagnon", "Paul", LocalDate.of(1940, 1, 1)),
                new PlanARemettre.Designation("SQ-CN", "Plan thérapeutique infirmier (PTI)", "PTI de M. Gagnon"),
                new VuesDesPlans.VueVersion(new VuesDesPlans.VueVersionResumee(2, LocalDate.of(2027, 3, 11),
                        "inf.tremblay", Instant.parse("2027-03-10T14:00:00Z"), "Bilan de la semaine",
                        situation.name(), "—", new VuesDesPlans.Bilan(0, 1, 0, 0)), elements, List.of()),
                situation, new PlanARemettre.Remise(langue, REMIS_LE, "inf.tremblay"));
    }

    static List<VuesDesPlans.VueElement> deuxElements() {
        return List.of(
                new VuesDesPlans.VueElement("c1", new VuesDesPlans.VueIntention("Plaie au talon → pression", null,
                        null, "Cicatrisation complète", "Pansement aux deux jours"),
                        List.of(new VuesDesPlans.VueResponsable("INTERVENANT", "Intervenant", "inf.tremblay",
                                "Julie Tremblay")),
                        new VuesDesPlans.VueSuivi(LocalDate.of(2027, 4, 15), "Plaie refermée", null, "ACTIF",
                                "Actif", null)),
                new VuesDesPlans.VueElement("c2", new VuesDesPlans.VueIntention("Risque de chute", null, null,
                        "Prévenir les chutes", "Barres d'appui"), List.of(),
                        new VuesDesPlans.VueSuivi(null, null, null, "CESSE", "Cessé", "Hébergement en CHSLD")));
    }
}
