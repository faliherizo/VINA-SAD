package ca.vinaitsolution.telesoin.application.soutien;

import ca.vinaitsolution.telesoin.application.donnees.Horodatage;
import ca.vinaitsolution.telesoin.application.journal.PeriodeDuJournal;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotParametres;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.ValeurDeParametre;
import ca.vinaitsolution.telesoin.domain.soutien.AccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.ActeDuSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.DepotAccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.RegistreDesActesDeSoutien;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Le soutien de la plateforme et deux établissements, en mémoire, fidèles aux contrats des ports : accès
 * et actes en ajout seul, décision concurrente refusée. L'horloge avance à la demande, pour vérifier
 * que l'autorisation se relit à chaque requête. Partagé par les essais et les scénarios BDD.
 */
public final class MondeDuSoutien {

    public static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    public static final IdentifiantEtablissement AILLEURS = IdentifiantEtablissement.abitibiTemiscamingue();
    public static final IdentifiantEtablissement EXPLOITATION = new IdentifiantEtablissement("EXPLOITATION");
    public static final Instant DEBUT = Instant.parse("2026-11-19T15:00:00Z");

    /** Le module « plateforme » tel que déclaré en production pour ce qui sert ici. */
    public static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme", "journal", "soutien"), true)
                    .avecParametres(ChampDeConfiguration.entier("journalPeriodeParDefautJours", 1, 90, 7),
                            ChampDeConfiguration.entier(PortesDuSoutien.PLAFOND, 1, 72, 8),
                            ChampDeConfiguration.fuseau("fuseauHoraire", "America/Toronto"))));

    private final AtomicInteger compteur = new AtomicInteger();
    private Instant maintenant = DEBUT;
    public final Map<UUID, AccesDeSoutien> acces = new LinkedHashMap<>();
    public final List<ActeDuSoutien> actes = new ArrayList<>();
    public final List<EntreeJournal> journal = new ArrayList<>();
    private final List<IdentifiantEtablissement> parametresDe = new ArrayList<>();
    private final List<ValeurDeParametre> parametres = new ArrayList<>();

    public final PortesDuSoutien portes;
    public final DemanderUnAccesDeSoutien demander;
    public final DeciderDesAccesDeSoutien decider;
    public final AgirSousAccesDeSoutien agir;

    public MondeDuSoutien() {
        Clock horloge = new Horloge();
        ParametresDEtablissement lecture = new ParametresDEtablissement(CATALOGUE, new Parametres(), horloge);
        portes = new PortesDuSoutien(new Acces(), new Actes(), new Etablissements(), lecture,
                new Horodatage(horloge, () -> new UUID(0x50, compteur.incrementAndGet()), lecture));
        demander = new DemanderUnAccesDeSoutien(portes);
        decider = new DeciderDesAccesDeSoutien(portes);
        agir = new AgirSousAccesDeSoutien(portes, new GardeDesModules(CATALOGUE, new AucunModule(), lecture),
                new Journal(), new PeriodeDuJournal(lecture, horloge));
    }

    public static ContexteAutorisation soutien(String qui) {
        return new ContexteAutorisation(qui, EXPLOITATION, Set.of(), Set.of(Role.ROLE_TS_SUPER_ADMIN));
    }

    public static ContexteAutorisation administration(String qui, IdentifiantEtablissement ou) {
        return new ContexteAutorisation(qui, ou, Set.of(), Set.of(Role.ROLE_TS_ADMINISTRATION));
    }

    public static ContexteAutorisation intervenante() {
        return new ContexteAutorisation("intervenante", ICI, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT));
    }

    public Instant maintenant() {
        return maintenant;
    }

    public void avancer(Duration duree) {
        maintenant = maintenant.plus(duree);
    }

    /** L'établissement fixe ce paramètre de la plateforme, en vigueur depuis longtemps. */
    public void fixer(IdentifiantEtablissement ou, String cle, String valeur) {
        parametresDe.add(ou);
        parametres.add(new ValeurDeParametre(new CleDeModule("plateforme"), cle, valeur, LocalDate.EPOCH, "essai",
                Instant.EPOCH));
    }

    /** Une entrée au journal de l'établissement, qui nomme un usager. */
    public void journaliser(IdentifiantEtablissement ou, Duration ilYA) {
        journal.add(EntreeJournal.de(ou, "intervenante", Set.of(Role.ROLE_TS_INTERVENANT),
                ActeJournalise.CONSULTER_DOSSIER, new IdentifiantUsager(UUID.randomUUID()), maintenant.minus(ilYA), 5,
                true));
    }

    private final class Horloge extends Clock {

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(maintenant, zone);
        }

        @Override
        public Instant instant() {
            return maintenant;
        }
    }

    private final class Acces implements DepotAccesDeSoutien {

        @Override
        public void demander(AccesDeSoutien demande) {
            acces.put(demande.identifiant(), demande);
        }

        @Override
        public void decider(AccesDeSoutien decide) {
            AccesDeSoutien connu = acces.get(decide.identifiant());
            if (connu.decisions().size() != decide.decisions().size() - 1) {
                throw new RegleMetierViolee("Cet accès vient d'être décidé par une autre personne.");
            }
            acces.put(decide.identifiant(), decide);
        }

        @Override
        public Optional<AccesDeSoutien> acces(UUID identifiant) {
            return Optional.ofNullable(acces.get(identifiant));
        }

        @Override
        public List<AccesDeSoutien> de(IdentifiantEtablissement etablissement) {
            return tous().stream().filter(un -> un.etablissement().equals(etablissement)).toList();
        }

        @Override
        public List<AccesDeSoutien> tous() {
            return acces.values().stream().sorted(Comparator.comparing(AccesDeSoutien::demandeLe).reversed()).toList();
        }
    }

    private final class Actes implements RegistreDesActesDeSoutien {

        @Override
        public void consigner(ActeDuSoutien acte) {
            actes.add(acte);
        }

        @Override
        public List<ActeDuSoutien> de(IdentifiantEtablissement etablissement, UUID identifiant) {
            return actes.stream().filter(acte -> acte.etablissement().equals(etablissement)
                    && acte.acces().equals(identifiant)).toList().reversed();
        }
    }

    private static final class Etablissements implements DepotEtablissements {

        private final Map<IdentifiantEtablissement, Etablissement> inscrits = Map.of(
                ICI, Etablissement.inscrire(ICI, "Capitale-Nationale", "exploitation", Instant.EPOCH),
                AILLEURS, Etablissement.inscrire(AILLEURS, "Abitibi", "exploitation", Instant.EPOCH));

        @Override
        public List<Etablissement> tous() {
            return List.copyOf(inscrits.values());
        }

        @Override
        public Optional<Etablissement> parIdentifiant(IdentifiantEtablissement identifiant) {
            return Optional.ofNullable(inscrits.get(identifiant));
        }

        @Override
        public void enregistrer(Etablissement etablissement) {
            throw new UnsupportedOperationException();
        }
    }

    private final class Parametres implements DepotParametres {

        @Override
        public List<ValeurDeParametre> historique(IdentifiantEtablissement etablissement, CleDeModule module) {
            List<ValeurDeParametre> retenues = new ArrayList<>();
            for (int i = 0; i < parametres.size(); i++) {
                if (parametresDe.get(i).equals(etablissement) && parametres.get(i).module().equals(module)) {
                    retenues.add(parametres.get(i));
                }
            }
            return retenues;
        }

        @Override
        public void ajouter(IdentifiantEtablissement etablissement, ValeurDeParametre valeur) {
            throw new UnsupportedOperationException();
        }
    }

    private static final class AucunModule implements DepotModulesDuTenant {

        @Override
        public ModulesDuTenant de(IdentifiantEtablissement etablissement) {
            return ModulesDuTenant.aucun(etablissement);
        }

        @Override
        public void enregistrer(ModulesDuTenant modulesDuTenant) {
            throw new UnsupportedOperationException();
        }
    }

    private final class Journal implements DepotJournal {

        @Override
        public void consigner(EntreeJournal entree) {
            journal.add(entree);
        }

        @Override
        public long compterAuteursActifs(ContexteAutorisation contexte, Instant depuis, Instant jusqua) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Map<ActeJournalise, Long> repartitionParActe(ContexteAutorisation contexte, Instant depuis,
                                                            Instant jusqua) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<CompteurAuteur> actesParAuteur(ContexteAutorisation contexte, Instant depuis, Instant jusqua,
                                                   int limite) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Page<EntreeJournal> consulter(ContexteAutorisation contexte, Instant depuis, Instant jusqua,
                                             Pagination pagination) {
            List<EntreeJournal> retenues = journal.stream()
                    .filter(entree -> entree.etablissement().equals(contexte.etablissement()))
                    .filter(entree -> !entree.survenuA().isBefore(depuis) && entree.survenuA().isBefore(jusqua))
                    .toList();
            return Page.de(retenues, pagination, retenues.size());
        }
    }
}
