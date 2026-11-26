package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.servicerendu.AppelTenu;
import ca.vinaitsolution.telesoin.domain.servicerendu.AppelsTenus;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotLiensDAppel;
import ca.vinaitsolution.telesoin.domain.servicerendu.LienDAppel;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Relier une occurrence planifiée aux appels qui l'ont réalisée (critère 5.8 du Devis, ADR-0074) : un appel ou une
 * téléconsultation planifiés se suivent jusqu'au réalisé. L'écran du service rendu propose les appels tenus avec
 * l'usager le jour de l'occurrence; un appel relié donne les heures réelles de la conversation, que la confirmation
 * reprend.
 */
public class RelierLesAppels {

    private final AccesAuxServicesRendus acces;
    private final AppelsTenus appels;
    private final DepotLiensDAppel liens;

    public RelierLesAppels(SourcesDesServicesRendus sources, AppelsTenus appels, DepotLiensDAppel liens) {
        this.acces = new AccesAuxServicesRendus(sources);
        this.appels = appels;
        this.liens = liens;
    }

    /**
     * Un appel, tel que l'écran le montre; les heures sont locales à l'établissement.
     *
     * @param debut le début de la conversation, {@code null} si l'appel n'a pas abouti
     */
    public record VueAppelTenu(String appel, String ouvertA, String debut, String fin, Long minutes,
                               boolean avecVideo) {
    }

    /** Les appels reliés à l'occurrence, et ceux du jour avec son usager qui pourraient l'être. */
    public record VueAppelsDeLOccurrence(String occurrence, List<VueAppelTenu> relies, List<VueAppelTenu> candidats) {
    }

    @Journalise(ActeJournalise.CONSULTER_UN_SERVICE_RENDU)
    public VueAppelsDeLOccurrence appels(ContexteAutorisation contexte, String occurrence) {
        AccesAuxServicesRendus.exigerLaConsultation(contexte);
        return vue(contexte, acces.occurrence(contexte, occurrence, AccesAuxServicesRendus.CONSULTER));
    }

    @Journalise(ActeJournalise.RELIER_UN_APPEL_A_UNE_OCCURRENCE)
    public VueAppelsDeLOccurrence relier(ContexteAutorisation contexte, String occurrence, UUID appel) {
        AccesAuxServicesRendus.exigerLaConsultation(contexte);
        OccurrencePrevue prevue = acces.occurrence(contexte, occurrence, AccesAuxServicesRendus.CONFIRMER);
        ZoneId fuseau = acces.fuseau(contexte);
        AppelTenu tenu = appelsDuJour(contexte, prevue, fuseau).stream()
                .filter(candidat -> candidat.appel().equals(appel)).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.application.servicerendu.appel-ete-tenu-avec-usager-jour-occurrence",
                        "Cet appel n'a pas été tenu avec l'usager le jour de "
                        + "l'occurrence."));
        LienDAppel.exigerCompatible(prevue, tenu, tenu.ouvertA().atZone(fuseau).toLocalDate());
        boolean dejaRelie = liens.deLOccurrence(contexte, prevue.identifiant()).stream()
                .anyMatch(lien -> lien.appel().equals(appel));
        if (!dejaRelie) {
            liens.lier(new LienDAppel(prevue.identifiant(), appel, contexte.etablissement(),
                    contexte.identifiantUtilisateur(), acces.horloge(contexte).instant()));
        }
        return vue(contexte, prevue);
    }

    private VueAppelsDeLOccurrence vue(ContexteAutorisation contexte, OccurrencePrevue prevue) {
        ZoneId fuseau = acces.fuseau(contexte);
        Set<UUID> relies = liens.deLOccurrence(contexte, prevue.identifiant()).stream().map(LienDAppel::appel)
                .collect(Collectors.toSet());
        List<AppelTenu> duJour = appelsDuJour(contexte, prevue, fuseau);
        return new VueAppelsDeLOccurrence(prevue.identifiant().toString(),
                duJour.stream().filter(appel -> relies.contains(appel.appel())).map(appel -> vue(appel, fuseau))
                        .toList(),
                duJour.stream().filter(appel -> !relies.contains(appel.appel())).map(appel -> vue(appel, fuseau))
                        .toList());
    }

    /** Les appels tenus avec l'usager de l'occurrence, le jour de l'occurrence; aucun sans usager. */
    private List<AppelTenu> appelsDuJour(ContexteAutorisation contexte, OccurrencePrevue prevue, ZoneId fuseau) {
        return prevue.usager().map(usager -> appels.deLUsager(contexte, usager, new Intervalle(
                prevue.jour().atStartOfDay(fuseau).toInstant(),
                prevue.jour().plusDays(1).atStartOfDay(fuseau).toInstant()))).orElse(List.of());
    }

    private static VueAppelTenu vue(AppelTenu appel, ZoneId fuseau) {
        return new VueAppelTenu(appel.appel().toString(), local(appel.ouvertA(), fuseau),
                appel.conversation().map(conversation -> local(conversation.debut(), fuseau)).orElse(null),
                appel.conversation().map(conversation -> local(conversation.fin(), fuseau)).orElse(null),
                appel.conversation().map(conversation -> conversation.duree().toMinutes()).orElse(null),
                appel.avecVideo());
    }

    private static String local(Instant instant, ZoneId fuseau) {
        return instant.atZone(fuseau).toLocalDateTime().toString();
    }
}
