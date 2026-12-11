package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.application.alerte.DelaisDePriseEnCharge;
import ca.vinaitsolution.telesoin.application.intervention.SeuilDeNoteTardive;
import ca.vinaitsolution.telesoin.application.organisation.GererLesParametresLocaux;
import ca.vinaitsolution.telesoin.application.organisation.ParametresDesLieux;
import ca.vinaitsolution.telesoin.application.planification.RegleDesConflitsDeLEtablissement;
import ca.vinaitsolution.telesoin.application.planification.SuivreLaRouteExecutee;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.tournee.ReglesDeLaTourneeDeLEtablissement;
import ca.vinaitsolution.telesoin.application.usager.ParametresAuLieu;
import ca.vinaitsolution.telesoin.domain.organisation.CibleDeSurcharge;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.SurchargeDeParametre;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.planification.GraviteDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.NatureDeConflit;
import ca.vinaitsolution.telesoin.domain.tournee.ReglesDeLaTournee;
import ca.vinaitsolution.telesoin.domain.usager.RattachementDeLUsager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * La structure et les paramètres SAD de US-613 (ADR-0214), sur doubles en mémoire : les modules déclarent leurs
 * paramètres localisables comme en production. Territoire GASPE (unités CLSC-PAB et CLSC-GAS) et territoire BAS;
 * l'équipe « Nuit » relève de CLSC-PAB, « Jour » de CLSC-GAS; inf.a part de CLSC-PAB, inf.b n'a pas de port d'attache;
 * U1 réside en GASPE, U2 en BAS, U3 n'est rattaché à aucun territoire.
 */
public final class ParametresSadParLieuDEssai {

    public static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    public static final Instant MAINTENANT = Instant.parse("2026-12-11T15:00:00Z");
    public static final LocalDate AUJOURD_HUI = LocalDate.of(2026, 12, 11);
    public static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneId.of("America/Toronto"));
    public static final IdentifiantEquipe NUIT = new IdentifiantEquipe(new UUID(613, 1));
    public static final IdentifiantEquipe JOUR = new IdentifiantEquipe(new UUID(613, 2));
    public static final IdentifiantEquipe SANS_UNITE = new IdentifiantEquipe(new UUID(613, 3));
    public static final IdentifiantUsager U1 = new IdentifiantUsager(new UUID(613, 11));
    public static final IdentifiantUsager U2 = new IdentifiantUsager(new UUID(613, 12));
    public static final IdentifiantUsager U3 = new IdentifiantUsager(new UUID(613, 13));

    /** Le catalogue : les quatre modules qui portent les cinq paramètres, déclarés comme en production. */
    public static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer(RegleDesConflitsDeLEtablissement.MODULE, "1", Set.of(),
                            Set.of("planification"), true)
                    .avecParametres(Stream.concat(Stream.of(NatureDeConflit.values())
                                    .map(nature -> ChampDeConfiguration.choix(nature.parametre(),
                                            nature.parDefaut().name(), GraviteDeConflit.AVERTISSEMENT.name(),
                                            GraviteDeConflit.BLOCAGE.name())),
                            Stream.of(ChampDeConfiguration.entier(SuivreLaRouteExecutee.PARAMETRE_TOLERANCE, 0, 240,
                                    SuivreLaRouteExecutee.TOLERANCE_PAR_DEFAUT)))
                            .toArray(ChampDeConfiguration[]::new))
                    .localisables(RegleDesConflitsDeLEtablissement.parametres())
                    .localisables(SuivreLaRouteExecutee.PARAMETRE_TOLERANCE),
            DescripteurDeModule.declarer(ReglesDeLaTourneeDeLEtablissement.MODULE, "1", Set.of(), Set.of("tournee"),
                            true)
                    .avecParametres(ChampDeConfiguration.entier(ReglesDeLaTourneeDeLEtablissement.JOURS_SUIVANTS, 0,
                                    ReglesDeLaTournee.JOURS_SUIVANTS_MAXIMUM, 0),
                            ChampDeConfiguration.entier(ReglesDeLaTourneeDeLEtablissement.CONSERVATION, 1,
                                    ReglesDeLaTournee.CONSERVATION_MAXIMALE_HEURES,
                                    ReglesDeLaTournee.CONSERVATION_PAR_DEFAUT_HEURES))
                    .localisables(ReglesDeLaTourneeDeLEtablissement.CONSERVATION),
            DescripteurDeModule.declarer(SeuilDeNoteTardive.MODULE, "1", Set.of(), Set.of("intervention"), true)
                    .avecParametres(ChampDeConfiguration.entier(SeuilDeNoteTardive.PARAMETRE, 60, 43_200,
                            SeuilDeNoteTardive.DEFAUT_MINUTES))
                    .localisables(SeuilDeNoteTardive.PARAMETRE),
            DescripteurDeModule.declarer(DelaisDePriseEnCharge.MODULE, "1", Set.of(), Set.of("alerte"), true)
                    .avecParametres(DelaisDePriseEnCharge.champs().toArray(ChampDeConfiguration[]::new))
                    .localisables(DelaisDePriseEnCharge.parametres())));

    private final ParametresDEssai etablissement = new ParametresDEssai(HORLOGE);
    private final SocleOrganisationnelEnMemoire.Surcharges surcharges = new SocleOrganisationnelEnMemoire.Surcharges();
    private final DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
    private final SocleOrganisationnelEnMemoire.Ports ports = new SocleOrganisationnelEnMemoire.Ports();
    private final SocleOrganisationnelEnMemoire.Rattachements rattachements =
            new SocleOrganisationnelEnMemoire.Rattachements();
    private final ParametresDesLieux parametresDesLieux = new ParametresDesLieux(
            new ParametresDEtablissement(CATALOGUE, etablissement, HORLOGE), CATALOGUE, surcharges);

    public ParametresSadParLieuDEssai() {
        organisation.enregistrerTerritoire(new Territoire("GASPE", ICI, "La Côte-de-Gaspé"));
        organisation.enregistrerTerritoire(new Territoire("BAS", ICI, "Le Bas-Saint-Laurent"));
        organisation.enregistrerPointDeService(new PointDeService("CLSC-PAB", ICI, "GASPE", "CLSC de Paspébiac",
                null));
        organisation.enregistrerPointDeService(new PointDeService("CLSC-GAS", ICI, "GASPE", "CLSC de Gaspé", null));
        organisation.enregistrerEquipe(Equipe.constituer(NUIT, ICI, "CLSC-PAB", "Nuit", Set.of("inf.a")));
        organisation.enregistrerEquipe(Equipe.constituer(JOUR, ICI, "CLSC-GAS", "Jour", Set.of("inf.b")));
        organisation.enregistrerEquipe(Equipe.constituer(SANS_UNITE, ICI, "INCONNUE", "Volante", Set.of("inf.c")));
        ports.enregistrer(new PortDAttache(ICI, "inf.a", "CLSC-PAB"));
        rattachements.enregistrer(new RattachementDeLUsager(U1, ICI, Optional.of("GASPE"), Set.of()));
        rattachements.enregistrer(new RattachementDeLUsager(U2, ICI, Optional.of("BAS"), Set.of()));
    }

    /** Une valeur de l'établissement, en vigueur depuis longtemps. */
    public ParametresSadParLieuDEssai etablissement(String module, String cle, String valeur) {
        etablissement.avec(ICI, module, cle, valeur);
        return this;
    }

    /** Une valeur pour un territoire ou une unité, en vigueur depuis le début de l'année; sans valeur, l'héritage. */
    public ParametresSadParLieuDEssai surcharger(CibleDeSurcharge cible, String module, String cle, String valeur) {
        surcharges.ajouter(ICI, new SurchargeDeParametre(cible, new CleDeModule(module), cle,
                Optional.ofNullable(valeur), LocalDate.of(2026, 1, 1), "admin", MAINTENANT));
        return this;
    }

    public ParametresAuLieu lieux() {
        return new ParametresAuLieu(parametresDesLieux, organisation, ports, rattachements);
    }

    public ParametresDesLieux parametresDesLieux() {
        return parametresDesLieux;
    }

    public SocleOrganisationnelEnMemoire.Surcharges surcharges() {
        return surcharges;
    }

    /** L'administration des paramètres par lieu, qui nomme chaque paramètre par « parametre.{cle}.libelle ». */
    public GererLesParametresLocaux gerer() {
        DepotModulesDuTenant socleSeulement = new DepotModulesDuTenant() {
            @Override
            public ModulesDuTenant de(IdentifiantEtablissement vise) {
                return ModulesDuTenant.aucun(vise);
            }

            @Override
            public void enregistrer(ModulesDuTenant modules) {
                throw new UnsupportedOperationException();
            }
        };
        return new GererLesParametresLocaux(parametresDesLieux, surcharges, organisation,
                new GardeDesModules(CATALOGUE, socleSeulement, vise -> HORLOGE))
                .nommePar(cle -> Optional.of("Libellé de " + cle));
    }

    public static ContexteAutorisation systeme() {
        return ContexteAutorisation.systeme(ICI);
    }

    public static ContexteAutorisation intervenante(String qui) {
        return new ContexteAutorisation(qui, ICI, Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT), Set.of());
    }

    public static ContexteAutorisation administration() {
        return new ContexteAutorisation("admin", ICI, Set.of(), EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
    }
}
