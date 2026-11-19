package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Devis 21.1, 21.2, 21.4 — l'inventaire des systèmes d'IA d'un établissement et la fiche de chacun,
 * exportés du registre tel qu'il sert ce jour-là.
 *
 * <p>Tiré du code en service et du registre, jamais rédigé à côté : le moteur est celui que
 * l'établissement a retenu, la signature celle que le moteur déclare, les tiers ceux qui reçoivent
 * réellement des données. Un inventaire écrit à la main finit toujours par diverger de ce qui tourne.
 */
public class ExporterLInventaireDeLIa {

    private final ConsulterLaGouvernanceDeLIa gouvernance;
    private final CalendrierDesEtablissements calendrier;

    public ExporterLInventaireDeLIa(ConsulterLaGouvernanceDeLIa gouvernance, CalendrierDesEtablissements calendrier) {
        this.gouvernance = gouvernance;
        this.calendrier = calendrier;
    }

    /**
     * L'inventaire exporté.
     *
     * @param jour         jour de production, au calendrier de l'établissement : l'inventaire vaut pour ce jour-là
     * @param produitA     instant de production
     * @param systemes     chaque système, avec sa fiche et ses moteurs (21.1, 21.2)
     * @param tiers        les moteurs offerts dont des données sortent du parc : sous-traitants et API tiers (21.4)
     * @param autorisations le registre des autorisations de l'organisme (Contrat 10.26)
     */
    public record InventaireDeLIa(String etablissement, LocalDate jour, Instant produitA, String situation,
                                  List<PerimetreDeLIa.VueSystemeDIa> systemes,
                                  List<PerimetreDeLIa.VueMoteurIa> tiers, List<VueAutorisationIa> autorisations) {
    }

    @Journalise(ActeJournalise.EXPORTER_L_INVENTAIRE_IA)
    public InventaireDeLIa exporter(ContexteAutorisation contexte) {
        ConsulterLaGouvernanceDeLIa.VueGouvernanceIa vue = gouvernance.pourLEtablissement(contexte);
        Clock horloge = calendrier.horlogeDe(contexte.etablissement());
        return new InventaireDeLIa(vue.etablissement(), LocalDate.now(horloge), horloge.instant(), vue.situation(),
                vue.usages(), tiers(vue.usages()), vue.autorisations());
    }

    /** Chaque moteur une fois, même offert pour plusieurs systèmes; par fournisseur, puis par clé. */
    private static List<PerimetreDeLIa.VueMoteurIa> tiers(List<PerimetreDeLIa.VueSystemeDIa> systemes) {
        Map<String, PerimetreDeLIa.VueMoteurIa> parCle = new LinkedHashMap<>();
        systemes.stream().flatMap(systeme -> systeme.moteurs().offerts().stream())
                .filter(PerimetreDeLIa.VueMoteurIa::transmetHorsDuParc)
                .forEach(moteur -> parCle.putIfAbsent(moteur.cle(), moteur));
        return parCle.values().stream()
                .sorted(Comparator.comparing(PerimetreDeLIa.VueMoteurIa::fournisseur)
                        .thenComparing(PerimetreDeLIa.VueMoteurIa::cle))
                .toList();
    }
}
