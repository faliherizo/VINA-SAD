package ca.vinaitsolution.telesoin.application.soutien;

import ca.vinaitsolution.telesoin.domain.soutien.AccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.ActeDuSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.DecisionSurLAcces;
import ca.vinaitsolution.telesoin.domain.soutien.PorteeDuSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.SituationDeLAcces;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Un accès de soutien tel que l'exploitation et l'établissement le voient : la demande, sa situation à
 * l'instant de la lecture, ses bornes, et l'échéance lue au calendrier de l'établissement.
 *
 * @param echeanceLocale fin de l'accès au fuseau de l'établissement ({@code fuseau}); absente avant l'approbation
 */
public record VueAccesDeSoutien(UUID identifiant, String etablissement, String demandeur, String motif,
                                String referenceDuBillet, List<VuePortee> portees, int heuresDemandees,
                                Instant demandeLe, String situation, String situationEnClair, Instant debut,
                                Instant fin, LocalDateTime echeanceLocale, String fuseau,
                                List<VueDecision> decisions) {

    public record VuePortee(String code, String libelle) {

        static VuePortee de(PorteeDuSoutien portee) {
            return new VuePortee(portee.name(), portee.libelle());
        }
    }

    public record VueDecision(String nature, String par, String motif, Instant le) {

        static VueDecision de(DecisionSurLAcces decision) {
            return new VueDecision(decision.nature().name(), decision.par(), decision.motif(), decision.le());
        }
    }

    /** Un acte fait sous l'accès : quelle lecture, par qui, quand. */
    public record VueActe(UUID identifiant, String portee, String libelle, String auteur, Instant survenuLe) {

        static VueActe de(ActeDuSoutien acte) {
            return new VueActe(acte.identifiant(), acte.portee().name(), acte.portee().libelle(), acte.auteur(),
                    acte.survenuLe());
        }
    }

    static VueAccesDeSoutien de(AccesDeSoutien acces, ZoneId fuseau, Instant maintenant) {
        SituationDeLAcces situation = acces.situationLe(maintenant);
        return new VueAccesDeSoutien(acces.identifiant(), acces.etablissement().code(), acces.demandeur(),
                acces.demande().motif(), acces.demande().referenceDuBillet(),
                acces.demande().portees().stream().sorted(Comparator.naturalOrder()).map(VuePortee::de).toList(),
                acces.demande().heures(), acces.demandeLe(), situation.name(), situation.enClair(),
                acces.debut().orElse(null), acces.fin().orElse(null),
                acces.echeanceAuCalendrier(fuseau).orElse(null), fuseau.getId(),
                acces.decisions().stream().map(VueDecision::de).toList());
    }
}
