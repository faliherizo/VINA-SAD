package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueEcarts;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueLigneDEcart;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueValeur;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDEcart;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * La file des écarts (critères 7.4 et 9.1 du Devis, ADR-0043) : sur une période d'au plus 31 jours, chaque
 * occurrence des équipes de sa portée est rapprochée — autorisé, planifié, rendu — et celles qui font écart
 * sont listées. Le service facturé n'est pas rapproché : aucune donnée de facturation n'est tenue.
 */
public class RapprocherLesServices {

    static final int JOURS_MAXIMUM = 31;
    static final int JOURS_PAR_DEFAUT = 7;

    private final AccesAuxServicesRendus acces;

    public RapprocherLesServices(SourcesDesServicesRendus sources) {
        this.acces = new AccesAuxServicesRendus(sources);
    }

    /**
     * @param du     premier jour, compris; par défaut, six jours avant le dernier
     * @param au     dernier jour, compris; par défaut, aujourd'hui au calendrier de l'établissement
     * @param equipe une seule équipe, ou toutes celles de la portée
     */
    @Journalise(ActeJournalise.CONSULTER_LES_ECARTS_DE_SERVICE)
    public VueEcarts ecarts(ContexteAutorisation contexte, LocalDate du, LocalDate au, UUID equipe) {
        AccesAuxServicesRendus.exigerLesEcarts(contexte);
        LocalDate dernier = au == null ? LocalDate.now(acces.horloge(contexte)) : au;
        LocalDate premier = du == null ? dernier.minusDays(JOURS_PAR_DEFAUT - 1L) : du;
        if (premier.isAfter(dernier) || ChronoUnit.DAYS.between(premier, dernier) >= JOURS_MAXIMUM) {
            throw new RegleMetierViolee("La période va du premier au dernier jour, %d jours au plus."
                    .formatted(JOURS_MAXIMUM));
        }
        List<Equipe> couvertes = acces.equipesCouvertes(contexte, AccesAuxServicesRendus.ECARTS);
        List<Equipe> visees = equipe == null ? couvertes : couvertes.stream()
                .filter(trouvee -> trouvee.identifiant().valeur().equals(equipe)).toList();
        if (visees.isEmpty() && equipe != null) {
            throw new RessourceIntrouvable("Équipe introuvable : " + equipe);
        }
        ZoneId fuseau = acces.fuseau(contexte);
        Intervalle periode = new Intervalle(premier.atStartOfDay(fuseau).toInstant(),
                dernier.plusDays(1).atStartOfDay(fuseau).toInstant());
        List<OccurrencePrevue> prevues = occurrences(contexte, visees, periode);
        return new VueEcarts(premier, dernier, equipe == null ? null : equipe.toString(), couvertes.stream()
                .map(trouvee -> new VueValeur(trouvee.identifiant().valeur().toString(), trouvee.libelle())).toList(),
                prevues.size(), lignes(contexte, prevues));
    }

    private List<OccurrencePrevue> occurrences(ContexteAutorisation contexte, List<Equipe> equipes,
                                               Intervalle periode) {
        List<OccurrencePrevue> toutes = new ArrayList<>();
        equipes.forEach(equipe -> toutes.addAll(acces.sources().ailleurs().occurrences()
                .deLEquipe(contexte, equipe.identifiant(), periode)));
        return toutes.stream().collect(Collectors.toMap(OccurrencePrevue::identifiant, Function.identity(),
                        (une, autre) -> une)).values().stream()
                .sorted(Comparator.comparing((OccurrencePrevue prevue) -> prevue.periode().debut())
                        .thenComparing(prevue -> prevue.identifiant().toString()))
                .toList();
    }

    private List<VueLigneDEcart> lignes(ContexteAutorisation contexte, List<OccurrencePrevue> prevues) {
        Map<UUID, ServiceRendu> services = prevues.isEmpty() ? Map.of() : acces.sources().services()
                .desOccurrences(contexte, prevues.stream().map(OccurrencePrevue::identifiant).toList());
        Rapprochements rapprochements = new Rapprochements(acces, contexte);
        LectureDesServicesRendus lecture = LectureDesServicesRendus.pour(acces, contexte, prevues);
        List<VueLigneDEcart> lignes = new ArrayList<>();
        for (OccurrencePrevue prevue : prevues) {
            Optional<ServiceRendu> service = Optional.ofNullable(services.get(prevue.identifiant()));
            Set<NatureDEcart> ecarts = rapprochements.de(prevue, service);
            if (!ecarts.isEmpty()) {
                lignes.add(new VueLigneDEcart(prevue.identifiant().toString(), prevue.jour(),
                        lecture.local(prevue.periode().debut()), lecture.usager(prevue), lecture.equipe(prevue),
                        lecture.service(prevue.service()), prevue.intervenants().stream().sorted().toList(),
                        service.map(lecture::statut).orElse(null), LectureDesServicesRendus.ecarts(ecarts)));
            }
        }
        return lignes;
    }
}
