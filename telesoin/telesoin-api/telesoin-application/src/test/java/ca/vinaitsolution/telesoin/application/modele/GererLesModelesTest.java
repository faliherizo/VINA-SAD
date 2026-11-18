package ca.vinaitsolution.telesoin.application.modele;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.cyclevie.CyclesDeVieDansLesModeles;
import ca.vinaitsolution.telesoin.application.cyclevie.GererLesCyclesDeVie;
import ca.vinaitsolution.telesoin.application.doubles.ContratsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.CyclesDeVieDEssai;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FinsDeContratEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles;
import ca.vinaitsolution.telesoin.application.questionnaire.FormulairesDansLesModeles;
import ca.vinaitsolution.telesoin.application.referentiel.ChargementDesReferentiels;
import ca.vinaitsolution.telesoin.application.tenant.GererLesEtablissements;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.plateforme.CycleDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele;
import ca.vinaitsolution.telesoin.domain.questionnaire.BrouillonQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.tache.CycleDeVieDesTaches;
import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.identite.DepotRolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.RolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModeles;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ModeleDeParametrage;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication.Issue;
import ca.vinaitsolution.telesoin.domain.referentiel.CatalogueDesReferentiels;
import ca.vinaitsolution.telesoin.domain.referentiel.DepotReferentiels;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.SaisieDeValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.SemenceDeValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Modèles de paramétrage : capture et application (DYN-06)")
class GererLesModelesTest {

    private static final IdentifiantEtablissement PILOTE = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantEtablissement CIBLE = new IdentifiantEtablissement("SQ-BSL");
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2027-01-15T12:00:00Z"), ZoneOffset.UTC);
    private static final ContexteAutorisation EXPLOITANT = new ContexteAutorisation("exploitation",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), EnumSet.of(Role.ROLE_TS_SUPER_ADMIN));

    private static final CatalogueDesModules MODULES = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("sad", "1", Set.of(), Set.of("sad"), true)
                    .avecPermissions("visites.planifier")
                    .avecReferentiels("type-de-visite", "categorie", "sous-categorie")));
    private static final CatalogueDesReferentiels TYPES = CatalogueDesReferentiels.constituer(MODULES, List.of(
            TypeDeReferentiel.declarer("type-de-visite", "sad").valeurs(SemenceDeValeur.de("SOINS", "Soins")),
            TypeDeReferentiel.declarer("categorie", "sad").valeurs(SemenceDeValeur.de("AIDE", "Aide")),
            TypeDeReferentiel.declarer("sous-categorie", "sad").sous("categorie")
                    .valeurs(SemenceDeValeur.de("REPAS", "Repas").sous("AIDE"))));

    private final AtomicLong compteur = new AtomicLong();
    private final Map<String, Map<UUID, ValeurDeReferentiel>> valeurs = new HashMap<>();
    private final DepotReferentiels depotReferentiels = new DepotReferentiels() {
        @Override
        public List<ValeurDeReferentiel> valeurs(IdentifiantEtablissement etablissement, String type) {
            return List.copyOf(valeurs.getOrDefault(etablissement.code() + type, Map.of()).values());
        }

        @Override
        public void enregistrer(Referentiel referentiel) {
            Map<UUID, ValeurDeReferentiel> parId = valeurs.computeIfAbsent(
                    referentiel.etablissement().code() + referentiel.type().cle(), cle -> new HashMap<>());
            referentiel.valeurs().forEach(valeur -> parId.put(valeur.id().valeur(), valeur));
        }
    };
    private final Map<String, List<RoleDEtablissement>> roles = new HashMap<>();
    private final DepotRolesDEtablissement depotRoles = new DepotRolesDEtablissement() {
        @Override
        public List<RoleDEtablissement> roles(IdentifiantEtablissement etablissement) {
            return List.copyOf(roles.getOrDefault(etablissement.code(), List.of()));
        }

        @Override
        public void enregistrer(RolesDEtablissement aEnregistrer) {
            roles.put(aEnregistrer.etablissement().code(), new ArrayList<>(aEnregistrer.roles()));
        }
    };
    private final List<RapportDApplication> rapports = new ArrayList<>();
    private final Map<String, ModeleDeParametrage> modeles = new HashMap<>();
    private final DepotModeles depotModeles = new DepotModeles() {
        @Override
        public List<ModeleDeParametrage> tous() {
            return List.copyOf(modeles.values());
        }

        @Override
        public Optional<ModeleDeParametrage> parCode(String code) {
            return Optional.ofNullable(modeles.get(code));
        }

        @Override
        public void enregistrer(ModeleDeParametrage modele) {
            modeles.put(modele.code(), modele);
        }

        @Override
        public void conserver(RapportDApplication rapport) {
            rapports.add(rapport);
        }

        @Override
        public List<RapportDApplication> rapportsDe(IdentifiantEtablissement etablissement) {
            return rapports.stream().filter(rapport -> rapport.etablissement().equals(etablissement)).toList();
        }
    };

    private final ChargementDesReferentiels chargementReferentiels =
            new ChargementDesReferentiels(TYPES, depotReferentiels, () -> new UUID(5, compteur.incrementAndGet()));
    private final ChargementDesRoles chargementRoles = new ChargementDesRoles(
            List.of(ModeleDeRole.de(Role.ROLE_TS_INTERVENANT, "Intervenant", true)), depotRoles,
            () -> new UUID(6, compteur.incrementAndGet()));
    private final ParametresDEssai parametres = new ParametresDEssai(HORLOGE);
    private final DepotsEnMemoire.Etablissements etablissements = new DepotsEnMemoire.Etablissements();
    private final DepotsEnMemoire.RedactionQuestionnaires redaction = new DepotsEnMemoire.RedactionQuestionnaires();
    private final CyclesDeVieDEssai cycles = new CyclesDeVieDEssai(HORLOGE);
    private final GererLesModeles gerer = new GererLesModeles(depotModeles, etablissements,
            new CiblesDesModeles(chargementReferentiels, chargementRoles, CatalogueDesPermissions.depuis(MODULES),
                    parametres.lecture(), parametres,
                    new FormulairesDansLesModeles(redaction, new DepotsEnMemoire.Provenances(), HORLOGE),
                    new CyclesDeVieDansLesModeles(cycles.cycles())), HORLOGE);
    private final InscrireSelonUnModele inscrireSelonUnModele = new InscrireSelonUnModele(
            new GererLesEtablissements(etablissements, new FinsDeContratEnMemoire(), new ContratsEnMemoire(), HORLOGE),
            gerer, depotModeles);

    {
        etablissements.enregistrer(Etablissement.inscrire(PILOTE, "Gaspésie", "exploitation", Instant.EPOCH));
        etablissements.enregistrer(Etablissement.inscrire(CIBLE, "Bas-Saint-Laurent", "exploitation", Instant.EPOCH));
    }

    /** Le pilote a ajouté une valeur, composé un rôle et exigé des mots de passe de 16 caractères. */
    private void configurerLePilote() {
        Referentiel visites = chargementReferentiels.charger(PILOTE, "type-de-visite");
        chargementReferentiels.enregistrer(visites.ajouter(
                new ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur(UUID.randomUUID()),
                new SaisieDeValeur("CONJOINTE", new Libelles("Visite conjointe", "Joint visit"), Map.of(), null, null),
                Optional.empty()));
        chargementRoles.enregistrer(chargementRoles.charger(PILOTE).creer(new IdentifiantRole(UUID.randomUUID()),
                "COORDINATION", "Coordination", Set.of("sad.visites.planifier"), CatalogueDesPermissions.depuis(MODULES)));
        parametres.avec(PILOTE, "identite", "motDePasseLongueurMinimale", "16");
    }

    @Test
    @DisplayName("capture les valeurs actives, les rôles personnalisés et les paramètres qui diffèrent du défaut")
    void capture() {
        configurerLePilote();
        ModeleDeParametrage modele = gerer.capturer(EXPLOITANT, "est-du-quebec", "Est-du-Québec", "SQ-GIM");

        assertThat(modele.valeurs()).extracting(ModeleDeParametrage.ValeurDeModele::code)
                .containsExactlyInAnyOrder("SOINS", "CONJOINTE", "AIDE");
        assertThat(modele.roles()).extracting(ModeleDeParametrage.RoleDeModele::code).containsExactly("COORDINATION");
        assertThat(modele.parametres()).containsExactly(
                new ModeleDeParametrage.ParametreDeModele("identite", "motDePasseLongueurMinimale", "16"));
        assertThat(gerer.lister(EXPLOITANT)).hasSize(1);
    }

    @Test
    @DisplayName("appliquer ajoute ce qui manque; appliquer de nouveau ne change rien; le rapport est conservé")
    void idempotence() {
        configurerLePilote();
        gerer.capturer(EXPLOITANT, "est-du-quebec", "Est-du-Québec", "SQ-GIM");

        RapportDApplication premier = gerer.appliquer(EXPLOITANT, "SQ-BSL", "est-du-quebec", false);
        assertThat(premier.nombre(Issue.AJOUTE)).as("CONJOINTE, COORDINATION, paramètre").isEqualTo(3);
        assertThat(premier.nombre(Issue.DEJA_PRESENT)).as("SOINS et AIDE, déjà semées").isEqualTo(2);
        assertThat(parametres.lecture().enVigueur(CIBLE, "identite").entier("motDePasseLongueurMinimale")).isEqualTo(16);

        RapportDApplication second = gerer.appliquer(EXPLOITANT, "SQ-BSL", "est-du-quebec", false);
        assertThat(second.nombre(Issue.AJOUTE)).isZero();
        assertThat(second.nombre(Issue.DEJA_PRESENT)).isEqualTo(5);
        assertThat(gerer.rapportsDe(EXPLOITANT, "SQ-BSL")).hasSize(2);
    }

    @Test
    @DisplayName("sans « aligner », ce que l'établissement a modifié reste; avec, le modèle l'emporte")
    void aligner() {
        configurerLePilote();
        gerer.capturer(EXPLOITANT, "est-du-quebec", "Est-du-Québec", "SQ-GIM");
        gerer.appliquer(EXPLOITANT, "SQ-BSL", "est-du-quebec", false);
        Referentiel visites = chargementReferentiels.charger(CIBLE, "type-de-visite");
        ValeurDeReferentiel conjointe = visites.parCode("CONJOINTE").orElseThrow();
        chargementReferentiels.enregistrer(visites.modifier(conjointe.id(), new SaisieDeValeur(null,
                Libelles.francais("Visite à deux"), Map.of(), null, null), Optional.empty()));
        parametres.ajouter(CIBLE, parametres.lecture().charger(CIBLE, "identite")
                .fixer("motDePasseLongueurMinimale", "20", null, parametres.lecture().aujourdHui(), "admin", Instant.EPOCH));

        gerer.appliquer(EXPLOITANT, "SQ-BSL", "est-du-quebec", false);
        assertThat(chargementReferentiels.charger(CIBLE, "type-de-visite").valeur(conjointe.id()).libelles().francais())
                .isEqualTo("Visite à deux");

        RapportDApplication aligne = gerer.appliquer(EXPLOITANT, "SQ-BSL", "est-du-quebec", true);
        assertThat(chargementReferentiels.charger(CIBLE, "type-de-visite").valeur(conjointe.id()).libelles().francais())
                .isEqualTo("Visite conjointe");
        assertThat(aligne.nombre(Issue.ALIGNE)).as("valeurs, rôle et paramètre alignés").isGreaterThanOrEqualTo(3);
        assertThat(parametres.lecture().enVigueur(CIBLE, "identite").entier("motDePasseLongueurMinimale")).isEqualTo(16);
    }

    @Test
    @DisplayName("un élément refusé figure au rapport avec sa raison, sans bloquer les autres")
    void refusAuRapport() {
        depotModeles.enregistrer(new ModeleDeParametrage("douteux", "Douteux", List.of(
                new ModeleDeParametrage.ValeurDeModele("inconnu", "X", "X", null, null),
                new ModeleDeParametrage.ValeurDeModele("sous-categorie", "LAVAGE", "Lavage", null, null),
                new ModeleDeParametrage.ValeurDeModele("type-de-visite", "PAS DE CODE", "X", null, null),
                new ModeleDeParametrage.ValeurDeModele("type-de-visite", "TELE", "Téléconsultation", null, null)),
                List.of(new ModeleDeParametrage.RoleDeModele("INTRUS", "Intrus", Set.of("plateforme.modules.gerer")),
                        new ModeleDeParametrage.RoleDeModele("INTERVENANT", "Intervenant", Set.of())),
                List.of(new ModeleDeParametrage.ParametreDeModele("identite", "motDePasseLongueurMinimale", "8"),
                        new ModeleDeParametrage.ParametreDeModele("inconnu", "x", "1")),
                List.of(), List.of(), "exploitation", Instant.EPOCH));

        RapportDApplication rapport = gerer.appliquer(EXPLOITANT, "SQ-BSL", "douteux", true);

        assertThat(rapport.nombre(Issue.REFUSE)).isEqualTo(6);
        assertThat(rapport.nombre(Issue.AJOUTE)).as("TELE passe malgré les refus voisins").isEqualTo(1);
        assertThat(rapport.lignes()).filteredOn(ligne -> ligne.element().equals("INTERVENANT"))
                .singleElement().extracting(RapportDApplication.Ligne::issue)
                .as("un rôle de départ n'est jamais réaligné").isEqualTo(Issue.DEJA_PRESENT);
        assertThat(rapport.lignes()).filteredOn(ligne -> ligne.issue() == Issue.REFUSE)
                .allMatch(ligne -> !ligne.motif().isBlank());
    }

    @Test
    @DisplayName("réservé à l'exploitation; modèle ou établissement inconnu refusés")
    void acces() {
        ContexteAutorisation administration = new ContexteAutorisation("admin", CIBLE, Set.of(),
                EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
        assertThatThrownBy(() -> gerer.lister(administration)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.appliquer(EXPLOITANT, "SQ-BSL", "inconnu", false))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> gerer.capturer(EXPLOITANT, "x", "X", "SQ-XX")).isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> gerer.rapportsDe(EXPLOITANT, "SQ-XX")).isInstanceOf(RessourceIntrouvable.class);
    }

    /** Le pilote a publié un formulaire et configuré le cycle des tâches. */
    private void configurerFormulaireEtCycle() {
        BrouillonQuestionnaire suivi = BrouillonQuestionnaire.creer("SUIVI-CHUTES", PILOTE, "Suivi des chutes",
                "pilote", Instant.EPOCH);
        suivi.definirLesQuestions(List.of(Question.ouiNon("CHUTE", "Avez-vous chuté?", true)), "pilote", Instant.EPOCH);
        redaction.enregistrerBrouillon(suivi);
        redaction.publier(ContexteAutorisation.systeme(PILOTE), suivi.publier(1, Instant.EPOCH));
        DefinitionDeCycleDeVie.Contenu defaut = CycleDeVieDesTaches.DECLARATION.parDefaut();
        new GererLesCyclesDeVie(cycles.cycles(), cycles.permissions()).publier(new ContexteAutorisation("admin.gim", PILOTE, Set.of(),
                EnumSet.of(Role.ROLE_TS_ADMINISTRATION)), CycleDeVieDesTaches.OBJET, new DefinitionDeCycleDeVie.Contenu(
                "A_FAIRE", defaut.etats(), defaut.transitions().subList(0, defaut.transitions().size() - 1)));
    }

    @Test
    @DisplayName("formulaires publiés et cycles configurés se capturent, s'appliquent et se réappliquent sans rien changer")
    void formulairesEtCycles() {
        configurerFormulaireEtCycle();
        ModeleDeParametrage modele = gerer.capturer(EXPLOITANT, "est-du-quebec", "Est-du-Québec", "SQ-GIM");
        assertThat(modele.formulaires()).extracting(FormulaireDeModele::code).containsExactly("SUIVI-CHUTES");
        assertThat(modele.cycles()).extracting(CycleDeModele::objet).containsExactly(CycleDeVieDesTaches.OBJET);

        RapportDApplication premier = gerer.appliquer(EXPLOITANT, "SQ-BSL", "est-du-quebec", false);
        assertThat(premier.lignes()).filteredOn(ligne -> ligne.issue() == Issue.AJOUTE)
                .extracting(RapportDApplication.Ligne::categorie).contains("formulaire", "cycle de vie");
        assertThat(cycles.cycles().enVigueur(CIBLE, CycleDeVieDesTaches.OBJET).publiePar()).isEqualTo("exploitation");

        RapportDApplication second = gerer.appliquer(EXPLOITANT, "SQ-BSL", "est-du-quebec", true);
        assertThat(second.lignes()).filteredOn(ligne -> !ligne.categorie().equals("référentiel"))
                .extracting(RapportDApplication.Ligne::issue).containsOnly(Issue.DEJA_PRESENT);
    }

    @Test
    @DisplayName("inscrire selon un modèle : l'établissement neuf reçoit le modèle, aligné; le rapport est conservé")
    void inscriptionSelonUnModele() {
        configurerLePilote();
        configurerFormulaireEtCycle();
        gerer.capturer(EXPLOITANT, "est-du-quebec", "Est-du-Québec", "SQ-GIM");

        InscrireSelonUnModele.Inscrit inscrit = inscrireSelonUnModele.inscrire(EXPLOITANT,
                new GererLesEtablissements.Inscription("SQ-EST", "Estrie", true), "est-du-quebec");

        assertThat(inscrit.etablissement().etat()).isEqualTo("EN_PREPARATION");
        assertThat(inscrit.rapport().aligner()).isTrue();
        assertThat(inscrit.rapport().nombre(Issue.REFUSE)).isZero();
        assertThat(redaction.brouillon(ContexteAutorisation.systeme(new IdentifiantEtablissement("SQ-EST")),
                "SUIVI-CHUTES")).isPresent();
        assertThat(gerer.rapportsDe(EXPLOITANT, "SQ-EST")).containsExactly(inscrit.rapport());
    }

    @Test
    @DisplayName("inscrire selon un modèle inexistant est refusé, et rien n'est inscrit; réservé à l'exploitation")
    void inscriptionSelonUnModeleInexistant() {
        assertThatThrownBy(() -> inscrireSelonUnModele.inscrire(EXPLOITANT,
                new GererLesEtablissements.Inscription("SQ-EST", "Estrie"), "inconnu"))
                .isInstanceOf(RessourceIntrouvable.class).hasMessageContaining("n'a pas été inscrit");
        assertThat(etablissements.parIdentifiant(new IdentifiantEtablissement("SQ-EST"))).isEmpty();

        ContexteAutorisation administration = new ContexteAutorisation("admin", CIBLE, Set.of(),
                EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
        assertThatThrownBy(() -> inscrireSelonUnModele.inscrire(administration,
                new GererLesEtablissements.Inscription("SQ-EST", "Estrie"), "inconnu")).isInstanceOf(AccesRefuse.class);
    }
}
