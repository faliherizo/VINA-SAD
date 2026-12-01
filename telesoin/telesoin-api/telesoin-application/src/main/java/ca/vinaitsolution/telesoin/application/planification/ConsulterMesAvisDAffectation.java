package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.route.AvisDAffectation;
import ca.vinaitsolution.telesoin.domain.route.DepotAvisDAffectation;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/**
 * Les avis d'affectation de l'intervenant connecté (critère 6.5, ADR-0069) : les interventions qui lui ont été
 * confiées ou retirées depuis trente jours, et la prise de connaissance de chacun. Chacun ne voit que les siens.
 */
public class ConsulterMesAvisDAffectation {

    static final Duration FENETRE = Duration.ofDays(30);

    private final AccesALaPlanification acces;
    private final DepotAvisDAffectation depot;

    public ConsulterMesAvisDAffectation(SourcesDeLaPlanification sources, DepotAvisDAffectation depot) {
        this.acces = new AccesALaPlanification(sources);
        this.depot = depot;
    }

    /** Un avis; les instants en heure locale de l'établissement. */
    public record VueAvis(String identifiant, String occurrence, String debut, String nature, String natureEnClair,
                          String motif, String par, String le, boolean prisEnConnaissance) {
    }

    @Journalise(ActeJournalise.CONSULTER_MES_AVIS_D_AFFECTATION)
    public List<VueAvis> mesAvis(ContexteAutorisation contexte) {
        AccesALaPlanification.exigerSonAgenda(contexte);
        Instant depuis = acces.horloge(contexte).instant().minus(FENETRE);
        ZoneId fuseau = acces.fuseau(contexte);
        return depot.deLIntervenant(contexte, contexte.identifiantUtilisateur(), depuis).stream()
                .map(avis -> vue(avis, fuseau)).toList();
    }

    @Journalise(ActeJournalise.PRENDRE_CONNAISSANCE_D_UN_AVIS)
    public VueAvis prendreConnaissance(ContexteAutorisation contexte, UUID identifiant) {
        AccesALaPlanification.exigerSonAgenda(contexte);
        AvisDAffectation trouve = depot.avis(contexte, identifiant)
                .filter(avis -> avis.intervenant().equals(contexte.identifiantUtilisateur()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.planification.avis-introuvable",
                        "Avis introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        AvisDAffectation lu = trouve.prendreConnaissance(acces.horloge(contexte).instant());
        if (!trouve.estPrisEnConnaissance()) {
            depot.prendreConnaissance(contexte, identifiant, lu.prisEnConnaissanceLe().orElseThrow());
        }
        return vue(lu, acces.fuseau(contexte));
    }

    private static VueAvis vue(AvisDAffectation avis, ZoneId fuseau) {
        return new VueAvis(avis.identifiant().toString(), avis.occurrence().toString(),
                avis.debut().atZone(fuseau).toLocalDateTime().toString(), avis.nature().name(),
                avis.nature().enClair(), avis.motif(), avis.par(), avis.le().atZone(fuseau).toLocalDateTime().toString(),
                avis.estPrisEnConnaissance());
    }
}
