package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.organisation.ParametresDesLieux;
import ca.vinaitsolution.telesoin.application.organisation.VueChoix;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.Localisation;
import ca.vinaitsolution.telesoin.domain.organisation.ParametresLocaux;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.organisation.ValeurResolue;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.ChargeDuTerritoire;
import ca.vinaitsolution.telesoin.domain.usager.DepotRattachementsDesUsagers;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Charge de cas des territoires : usagers rattachés, intervenants attachés, capacité selon la cible
 * qui vaut dans chaque unité (fondation des critères 5.9 et 5.10; démonstration du critère 1.3).
 *
 * <p>C'est le premier cas d'utilisation à lire un paramètre <strong>par lieu</strong> : la charge de
 * cas cible par intervenant se résout unité par unité — unité, puis territoire, puis établissement,
 * puis défaut du module (ADR-0024). La provenance accompagne chaque cible, pour qu'un gestionnaire
 * sache si le chiffre a été décidé pour ce CLSC ou hérité de tout l'établissement.
 */
public class ConsulterLaChargeDesTerritoires {

    /** Module qui déclare le paramètre, et le paramètre lui-même. */
    public static final String MODULE = "usager";
    public static final String CHARGE_CIBLE = "chargeDeCasCibleParIntervenant";

    private final DepotOrganisation organisation;
    private final DepotPortsDAttache ports;
    private final DepotRattachementsDesUsagers rattachements;
    private final ParametresDesLieux parametres;
    private final ConsulterLesReferentiels referentiels;

    public ConsulterLaChargeDesTerritoires(DepotOrganisation organisation, DepotPortsDAttache ports,
                                           DepotRattachementsDesUsagers rattachements, ParametresDesLieux parametres,
                                           ConsulterLesReferentiels referentiels) {
        this.organisation = organisation;
        this.ports = ports;
        this.rattachements = rattachements;
        this.parametres = parametres;
        this.referentiels = referentiels;
    }

    /** Une unité : ses intervenants, la cible qui y vaut et d'où elle vient. */
    public record VueUnite(String code, String libelle, boolean active, long intervenants, long cible,
                           String provenance, String codeSource) {
    }

    public record VueProgramme(VueChoix programme, long usagers) {
    }

    public record VueTerritoire(String code, String libelle, boolean actif, long usagers, long intervenants,
                                long capacite, boolean capacitePartielle, long depassement,
                                List<VueProgramme> programmes, List<VueUnite> unites) {
    }

    public record VueCharge(LocalDate le, List<VueTerritoire> territoires) {
    }

    public VueCharge consulter(ContexteAutorisation contexte) {
        contexte.exigerPermission("usager.charge-des-territoires.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
        LocalDate aujourdHui = parametres.aujourdHui(contexte.etablissement());
        ParametresLocaux cibles = parametres.charger(contexte.etablissement(), MODULE);
        List<PointDeService> unites = organisation.pointsDeService(contexte, null);
        Map<String, Long> intervenants = ports.intervenantsParUnite(contexte);
        Map<String, Long> usagers = rattachements.usagersParTerritoire(contexte);
        Map<String, Map<IdentifiantValeur, Long>> parProgramme = rattachements.usagersParTerritoireEtProgramme(contexte);
        Function<IdentifiantValeur, ValeurDeReferentiel> programmes = referentiels.resolveur(
                contexte.etablissement(), ReferentielsDeLOrganisation.PROGRAMME);
        List<VueTerritoire> vues = organisation.territoires(contexte).stream().map(territoire -> {
            List<VueUnite> sesUnites = unites.stream()
                    .filter(unite -> unite.codeTerritoire().equals(territoire.code()))
                    .map(unite -> vue(unite, intervenants.getOrDefault(unite.code(), 0L),
                            cible(cibles, aujourdHui, unite)))
                    .toList();
            return vue(territoire, usagers.getOrDefault(territoire.code(), 0L), sesUnites,
                    parProgramme.getOrDefault(territoire.code(), Map.of()), programmes);
        }).toList();
        return new VueCharge(aujourdHui, vues);
    }

    private static ValeurResolue cible(ParametresLocaux cibles, LocalDate jour, PointDeService unite) {
        return cibles.resoudre(jour, Localisation.deLUnite(unite)).stream()
                .filter(valeur -> valeur.cle().equals(CHARGE_CIBLE)).findFirst().orElseThrow();
    }

    private static VueUnite vue(PointDeService unite, long intervenants, ValeurResolue cible) {
        return new VueUnite(unite.code(), unite.libelle(), unite.actif(), intervenants,
                Long.parseLong(cible.valeur()), cible.niveau(), cible.codeSource());
    }

    private static VueTerritoire vue(Territoire territoire, long usagers, List<VueUnite> unites,
                                     Map<IdentifiantValeur, Long> parProgramme,
                                     Function<IdentifiantValeur, ValeurDeReferentiel> programmes) {
        ChargeDuTerritoire charge = new ChargeDuTerritoire(territoire.code(), usagers, unites.stream()
                .map(unite -> new ChargeDuTerritoire.Unite(unite.code(), unite.intervenants(), unite.cible()))
                .toList());
        List<VueProgramme> repartition = parProgramme.entrySet().stream()
                .map(entree -> new VueProgramme(VueChoix.de(programmes.apply(entree.getKey())), entree.getValue()))
                .sorted(Comparator.comparing(programme -> programme.programme().libelle()))
                .toList();
        return new VueTerritoire(territoire.code(), territoire.libelle(), territoire.actif(), usagers,
                charge.intervenants(), charge.capacite(), charge.capacitePartielle(), charge.depassement(),
                repartition, unites);
    }
}
