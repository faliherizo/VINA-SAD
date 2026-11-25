package ca.vinaitsolution.telesoin.application.billetterie;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.billetterie.SyntheseDeLaBilletterie;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;

/**
 * Le soutien du mois au rapport d'exploitation (Devis 13.8; ADR-0105) : délais de prise en charge et de résolution
 * réels, et respect des cibles, pour les demandes ouvertes pendant le mois du calendrier du soutien. Réservé à
 * l'exploitation de la plateforme; la lecture est journalisée.
 */
public class ConsulterLeRapportDuSoutien {

    private final PortesDeLaBilletterie portes;

    public ConsulterLeRapportDuSoutien(PortesDeLaBilletterie portes) {
        this.portes = portes;
    }

    /** Le mois donné, ou le mois en cours s'il n'est pas donné. */
    @Journalise(ActeJournalise.CONSULTER_LA_BILLETTERIE_DU_SOUTIEN)
    public VueDuRapportDuSoutien duMois(ContexteAutorisation contexte, YearMonth mois) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        Instant maintenant = portes.maintenant();
        ZoneId fuseau = portes.regles().calendrier().fuseau();
        YearMonth vise = mois == null ? YearMonth.from(maintenant.atZone(fuseau)) : mois;
        FenetreTemporelle periode = new FenetreTemporelle(vise.atDay(1).atStartOfDay(fuseau).toInstant(),
                vise.plusMonths(1).atDay(1).atStartOfDay(fuseau).toInstant().minusNanos(1));
        return VueDuRapportDuSoutien.de(vise, SyntheseDeLaBilletterie.de(periode, portes.suivi().ouvertesPendant(periode),
                portes.regles(), maintenant), portes.regles());
    }
}
