package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueEcarts;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueFacturee;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueFactureeSansOccurrence;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueLigneDEcart;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueValeur;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDEcart;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.Rapprochement;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceFacture;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServicesFactures;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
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
 * sont listées. Le service facturé l'est aussi (ADR-0071) : les lignes des factures de prestataires qui facturent une
 * occurrence s'y joignent, et une ligne discordante fait écart; une ligne facturée pour un usager de la file sans
 * occurrence qu'elle facture est listée à part. Les autres lignes restent à l'écran des factures (critère 9.1) : la
 * file ne montre que des usagers des équipes de sa portée.
 */
public class RapprocherLesServices {

    static final int JOURS_MAXIMUM = 31;
    static final int JOURS_PAR_DEFAUT = 7;

    private final AccesAuxServicesRendus acces;
    private final ServicesFactures factures;

    public RapprocherLesServices(SourcesDesServicesRendus sources, ServicesFactures factures) {
        this.acces = new AccesAuxServicesRendus(sources);
        this.factures = factures;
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
            throw new RegleMetierViolee("refus.application.servicerendu.periode-va-premier-dernier-jour-jours-plus",
                    "La période va du premier au dernier jour, {{joursMaximum}} jours au plus.",
                    ParametreDeRefus.texte("joursMaximum", String.valueOf(JOURS_MAXIMUM)));
        }
        List<Equipe> couvertes = acces.equipesCouvertes(contexte, AccesAuxServicesRendus.ECARTS);
        List<Equipe> visees = equipe == null ? couvertes : couvertes.stream()
                .filter(trouvee -> trouvee.identifiant().valeur().equals(equipe)).toList();
        if (visees.isEmpty() && equipe != null) {
            throw new RessourceIntrouvable("refus.application.servicerendu.equipe-introuvable",
                    "Équipe introuvable : {{equipe}}",
                    ParametreDeRefus.texte("equipe", String.valueOf(equipe)));
        }
        ZoneId fuseau = acces.fuseau(contexte);
        Intervalle periode = new Intervalle(premier.atStartOfDay(fuseau).toInstant(),
                dernier.plusDays(1).atStartOfDay(fuseau).toInstant());
        List<OccurrencePrevue> prevues = occurrences(contexte, visees, periode);
        List<ServiceFacture> facturees = factures.du(contexte, premier, dernier);
        LectureDesServicesRendus lecture = LectureDesServicesRendus.pour(acces, contexte, prevues);
        Set<ServiceFacture> rattachees = new HashSet<>();
        List<VueLigneDEcart> lignes = lignes(contexte, prevues, facturees, rattachees, lecture);
        return new VueEcarts(premier, dernier, equipe == null ? null : equipe.toString(), couvertes.stream()
                .map(trouvee -> new VueValeur(trouvee.identifiant().valeur().toString(), trouvee.libelle())).toList(),
                prevues.size(), lignes, sansOccurrence(prevues, facturees, rattachees, lecture));
    }

    /** Les lignes facturées pour un usager de la file, qui ne facturent aucune de ses occurrences. */
    private static List<VueFactureeSansOccurrence> sansOccurrence(List<OccurrencePrevue> prevues,
                                                                  List<ServiceFacture> facturees,
                                                                  Set<ServiceFacture> rattachees,
                                                                  LectureDesServicesRendus lecture) {
        Set<IdentifiantUsager> usagers = prevues.stream().flatMap(prevue -> prevue.usager().stream())
                .collect(Collectors.toSet());
        return facturees.stream().filter(facturee -> !rattachees.contains(facturee))
                .filter(facturee -> facturee.usager().filter(usagers::contains).isPresent())
                .map(facturee -> new VueFactureeSansOccurrence(facturee.facture(), facturee.prestataire(),
                        facturee.rang(), facturee.jour(), lecture.usager(facturee.usager().orElseThrow()),
                        facturee.service().map(service -> lecture.service(service).libelle())
                                .orElse(facturee.codeDeService()), facturee.ecarts()))
                .toList();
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

    private List<VueLigneDEcart> lignes(ContexteAutorisation contexte, List<OccurrencePrevue> prevues,
                                        List<ServiceFacture> facturees, Set<ServiceFacture> rattachees,
                                        LectureDesServicesRendus lecture) {
        Map<UUID, ServiceRendu> services = prevues.isEmpty() ? Map.of() : acces.sources().services()
                .desOccurrences(contexte, prevues.stream().map(OccurrencePrevue::identifiant).toList());
        Rapprochements rapprochements = new Rapprochements(acces, contexte);
        List<VueLigneDEcart> lignes = new ArrayList<>();
        for (OccurrencePrevue prevue : prevues) {
            Optional<ServiceRendu> service = Optional.ofNullable(services.get(prevue.identifiant()));
            IdentifiantValeur rendu = service.map(trouve -> trouve.enVigueur().constat().service())
                    .orElse(prevue.service());
            List<ServiceFacture> siennes = facturees.stream().filter(facturee -> facturee.facture(prevue, rendu))
                    .toList();
            rattachees.addAll(siennes);
            Set<NatureDEcart> ecarts = EnumSet.noneOf(NatureDEcart.class);
            ecarts.addAll(rapprochements.de(prevue, service));
            ecarts.addAll(Rapprochement.facturation(siennes));
            if (!ecarts.isEmpty()) {
                lignes.add(new VueLigneDEcart(prevue.identifiant().toString(), prevue.jour(),
                        lecture.local(prevue.periode().debut()), lecture.usager(prevue), lecture.equipe(prevue),
                        lecture.service(prevue.service()), prevue.intervenants().stream().sorted().toList(),
                        service.map(lecture::statut).orElse(null), LectureDesServicesRendus.ecarts(ecarts),
                        siennes.stream().map(facturee -> new VueFacturee(facturee.facture(), facturee.prestataire(),
                                facturee.rang(), facturee.ecarts())).toList()));
            }
        }
        return lignes;
    }
}
