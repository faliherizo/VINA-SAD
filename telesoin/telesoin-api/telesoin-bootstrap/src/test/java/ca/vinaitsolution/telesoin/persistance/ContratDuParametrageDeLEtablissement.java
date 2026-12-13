package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.DepotCyclesDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.EtatDuCycle;
import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import ca.vinaitsolution.telesoin.domain.libelle.CleDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.DepotSurchargesDeLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.SurchargeDeLibelle;
import ca.vinaitsolution.telesoin.domain.organisation.CibleDeSurcharge;
import ca.vinaitsolution.telesoin.domain.organisation.DepotSurchargesDeParametres;
import ca.vinaitsolution.telesoin.domain.organisation.SurchargeDeParametre;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.ChoixDeMoteurIa;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotChoixDesMoteursIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotConfigurationsDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.TraceDeSaisie;
import ca.vinaitsolution.telesoin.domain.plateforme.VersionDeReglages;
import ca.vinaitsolution.telesoin.domain.tenant.ContactDEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.ContactsDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContacts;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Contrat des ports du paramétrage de l'établissement portés en JPA au lot h-8 (US-609-h8, ADR-0229) — moteurs d'IA
 * retenus, réglages des modules et leurs versions publiées, contacts de l'organisme, cycles de vie, surcharges de
 * libellés et de paramètres —, joué sur chaque SGBD, chaque appel sous la portée de l'établissement qu'il vise : chaque
 * écrit se relit à l'identique et dans son ordre; un historique en ajout seul refuse deux saisies de même clé; une
 * version ne se publie que si elle dit quelque chose de neuf, et deux publications simultanées du même cycle n'en
 * gardent qu'une, sans erreur; rien ne franchit l'établissement.
 */
public interface ContratDuParametrageDeLEtablissement extends BaseDuContratJpa {

    /** Un instant de référence, à la microseconde : la précision des deux SGBD. */
    Instant LE = Instant.parse("2026-12-13T15:00:00.123456Z");

    DepotChoixDesMoteursIa depotDesMoteursIa();

    DepotConfigurationsDesModules depotDesConfigurationsDesModules();

    DepotContacts depotDesContacts();

    DepotCyclesDeVie depotDesCyclesDeVie();

    DepotSurchargesDeLibelles depotDesSurchargesDeLibelles();

    DepotSurchargesDeParametres depotDesSurchargesDeParametres();

    private static CleDeModule moduleNeuf() {
        return new CleDeModule("contrat-" + UUID.randomUUID().toString().substring(0, 8));
    }

    private static ConfigurationDeModule configuration(CleDeModule module, Map<String, String> valeurs) {
        return new ConfigurationDeModule(module, new TreeMap<>(valeurs));
    }

    private static SignatureDeVersion signature(int secondes) {
        return new SignatureDeVersion("admin.h8", LE.plusSeconds(secondes));
    }

    private static DefinitionDeCycleDeVie cycle(String objet, int version, String libelleFinal, int secondes) {
        return new DefinitionDeCycleDeVie(objet, version, new DefinitionDeCycleDeVie.Contenu("A_FAIRE",
                List.of(new EtatDuCycle("A_FAIRE", "À faire", "A_FAIRE"),
                        new EtatDuCycle("A_VALIDER", "À valider", "EN_COURS"),
                        new EtatDuCycle("FAITE", libelleFinal, "FAITE")),
                List.of(new TransitionDuCycle("SOUMETTRE", "Soumettre", "A_FAIRE", "A_VALIDER",
                                "prise-en-charge.taches.gerer", false),
                        new TransitionDuCycle("VALIDER", "Valider", "A_VALIDER", "FAITE",
                                "dossier-sante.dossier.consigner", true))),
                "admin.h8", LE.plusSeconds(secondes));
    }

    @Test
    @DisplayName("moteurs d'IA : l'historique se relit par système, le plus récent d'abord; un même instant est "
            + "refusé")
    default void moteursIaEnAjoutSeul() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotChoixDesMoteursIa depot = sousLaPortee(DepotChoixDesMoteursIa.class, depotDesMoteursIa());
        ChoixDeMoteurIa local = new ChoixDeMoteurIa("interpretation", "interpretation-local", LocalDate.of(2027, 1, 4),
                "Décision de l'organisme", new TraceDeSaisie("admin.h8", LE));
        ChoixDeMoteurIa infonuagique = new ChoixDeMoteurIa("interpretation", "interpretation-azure",
                LocalDate.of(2027, 3, 1), "Essai encadré", new TraceDeSaisie("admin.h8", LE.plusSeconds(60)));
        ChoixDeMoteurIa guide = new ChoixDeMoteurIa("guide", "guide-local", LocalDate.of(2027, 1, 4),
                "Retour aux règles locales", new TraceDeSaisie("admin.h8", LE));
        depot.ajouter(ici, infonuagique);
        depot.ajouter(ici, local);
        depot.ajouter(ici, guide);

        assertThat(depot.de(ici).historique("interpretation")).containsExactly(infonuagique, local);
        assertThat(depot.de(ici).historique("guide")).containsExactly(guide);
        assertThat(depot.de(ailleurs).historique("interpretation")).isEmpty();
        assertThatThrownBy(() -> depot.ajouter(ici, new ChoixDeMoteurIa("interpretation", "autre",
                LocalDate.of(2027, 5, 1), "Doublon", new TraceDeSaisie("intrus", LE))))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(depot.de(ici).historique("interpretation")).containsExactly(infonuagique, local);
    }

    @Test
    @DisplayName("réglages des modules : remplacés entiers; une version par changement, aucune sinon")
    default void reglagesEtLeursVersions() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotConfigurationsDesModules depot = sousLaPortee(DepotConfigurationsDesModules.class,
                depotDesConfigurationsDesModules());
        CleDeModule module = moduleNeuf();
        ConfigurationDeModule initiale = configuration(module, Map.of("delai", "30", "fuseau", "America/Toronto"));
        ConfigurationDeModule modifiee = configuration(module, Map.of("delai", "45"));

        depot.enregistrer(ici, initiale, signature(0));
        depot.enregistrer(ici, initiale, signature(10));
        depot.enregistrer(ici, modifiee, signature(20));

        assertThat(depot.saisieDe(ici, module)).containsExactly(Map.entry("delai", "45"));
        VersionDeReglages premiere = VersionDeReglages.publier(initiale, null, signature(0));
        assertThat(depot.versions(ici, module)).containsExactly(premiere,
                VersionDeReglages.publier(modifiee, premiere, signature(20)));
        assertThat(depot.saisieDe(ailleurs, module)).isEmpty();
        assertThat(depot.versions(ailleurs, module)).isEmpty();
    }

    @Test
    @DisplayName("contacts : la liste se remplace d'un bloc et se relit dans l'ordre de saisie, par établissement")
    default void contactsRemplacesEnBloc() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotContacts depot = sousLaPortee(DepotContacts.class, depotDesContacts());
        ContactDEtablissement contrat = new ContactDEtablissement("Responsable du contrat", "Line Arsenault",
                "line.arsenault@exemple.qc.ca", null);
        ContactDEtablissement securite = new ContactDEtablissement("Responsable de la sécurité", "Paul Roy",
                "paul.roy@exemple.qc.ca", "418 555-0101");
        ContactDEtablissement soutien = new ContactDEtablissement("Soutien", "Équipe TI", "ti@exemple.qc.ca", null);

        depot.enregistrer(new ContactsDeLEtablissement(ici, List.of(securite, contrat, soutien)));
        depot.enregistrer(new ContactsDeLEtablissement(ailleurs, List.of(soutien)));
        assertThat(depot.de(ici).contacts()).containsExactly(securite, contrat, soutien);

        depot.enregistrer(new ContactsDeLEtablissement(ici, List.of(contrat)));
        assertThat(depot.de(ici).contacts()).containsExactly(contrat);
        assertThat(depot.de(ailleurs).contacts()).containsExactly(soutien);

        depot.enregistrer(new ContactsDeLEtablissement(ici, List.of()));
        assertThat(depot.de(ici).contacts()).isEmpty();
        assertThat(depot.de(ailleurs).contacts()).containsExactly(soutien);
    }

    @Test
    @DisplayName("cycles de vie : versions relues avec leurs états et transitions rangés, la plus récente d'abord; "
            + "un numéro déjà publié n'est pas réécrit, même entre publications simultanées")
    default void cyclesDeViePublies() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotCyclesDeVie depot = sousLaPortee(DepotCyclesDeVie.class, depotDesCyclesDeVie());
        DefinitionDeCycleDeVie premiere = cycle("tache", 1, "Faite", 0);
        DefinitionDeCycleDeVie seconde = cycle("tache", 2, "Terminée", 60);
        DefinitionDeCycleDeVie troisieme = cycle("tache", 3, "Close", 120);

        assertThat(depot.publier(ici, premiere)).isTrue();
        assertThat(depot.publier(ici, cycle("tache", 1, "Intruse", 30))).as("numéro déjà publié").isFalse();
        assertThat(depot.publier(ici, seconde)).isTrue();
        assertThat(depot.publier(ici, cycle("demande", 1, "Servie", 0))).as("autre objet").isTrue();
        List<Boolean> simultanees = PlanificationEtTerrainDuContratJpa.ensemble(() -> depot.publier(ici, troisieme));

        assertThat(simultanees).as("une seule publication l'emporte, sans erreur").containsOnlyOnce(true)
                .hasSize(PlanificationEtTerrainDuContratJpa.FILS);
        assertThat(depot.versions(ici, "tache")).containsExactly(troisieme, seconde, premiere);
        assertThat(depot.version(ici, "tache", 1)).contains(premiere);
        assertThat(depot.version(ici, "tache", 4)).isEmpty();
        assertThat(depot.versions(ici, "inconnu")).isEmpty();
        assertThat(depot.versions(ailleurs, "tache")).isEmpty();
        assertThat(depot.version(ailleurs, "tache", 1)).isEmpty();
    }

    @Test
    @DisplayName("surcharges de libellés : relues dans l'ordre de saisie, même au même instant; retour au libellé livré")
    default void surchargesDeLibelles() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotSurchargesDeLibelles depot = sousLaPortee(DepotSurchargesDeLibelles.class,
                depotDesSurchargesDeLibelles());
        CleDeLibelle cle = new CleDeLibelle("accueil.titre");
        SurchargeDeLibelle tardive = new SurchargeDeLibelle(cle, new LangueDeLibelle("fr"), Optional.of("Bienvenue"),
                "admin.h8", LE.plusSeconds(60));
        SurchargeDeLibelle premiere = new SurchargeDeLibelle(cle, new LangueDeLibelle("fr"), Optional.of("Accueil"),
                "admin.h8", LE);
        SurchargeDeLibelle retour = new SurchargeDeLibelle(cle, new LangueDeLibelle("fr"), Optional.empty(),
                "admin.h8", LE);
        SurchargeDeLibelle anglaise = new SurchargeDeLibelle(cle, new LangueDeLibelle("en"), Optional.of("Welcome"),
                "admin.h8", LE);
        depot.ajouter(ici, tardive);
        depot.ajouter(ici, premiere);
        depot.ajouter(ici, retour);
        depot.ajouter(ici, anglaise);

        assertThat(depot.historique(ici)).containsExactly(premiere, retour, anglaise, tardive);
        assertThat(depot.historique(ailleurs)).isEmpty();
    }

    @Test
    @DisplayName("surcharges de paramètres : relues par module, dans l'ordre de saisie; retour à l'héritage; une même "
            + "saisie est refusée")
    default void surchargesDeParametres() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotSurchargesDeParametres depot = sousLaPortee(DepotSurchargesDeParametres.class,
                depotDesSurchargesDeParametres());
        CleDeModule module = moduleNeuf();
        CleDeModule autreModule = moduleNeuf();
        CibleDeSurcharge unite = new CibleDeSurcharge("UNITE", "UNITE-1");
        SurchargeDeParametre retour = new SurchargeDeParametre(unite, module, "delai", Optional.empty(),
                LocalDate.of(2027, 2, 1), "admin.h8", LE.plusSeconds(60));
        SurchargeDeParametre delai = new SurchargeDeParametre(unite, module, "delai", Optional.of("15"),
                LocalDate.of(2027, 1, 4), "admin.h8", LE);
        SurchargeDeParametre territoire = new SurchargeDeParametre(new CibleDeSurcharge("TERRITOIRE", "NORD"),
                autreModule, "delai", Optional.of("20"), LocalDate.of(2027, 1, 4), "admin.h8", LE);
        depot.ajouter(ici, retour);
        depot.ajouter(ici, delai);
        depot.ajouter(ici, territoire);

        assertThat(depot.historique(ici, module)).containsExactly(delai, retour);
        assertThat(depot.historique(ici, autreModule)).containsExactly(territoire);
        assertThat(depot.historique(ailleurs, module)).isEmpty();
        assertThatThrownBy(() -> depot.ajouter(ici, new SurchargeDeParametre(unite, module, "delai",
                Optional.of("99"), LocalDate.of(2027, 1, 4), "intrus", LE)))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(depot.historique(ici, module)).containsExactly(delai, retour);
    }
}
