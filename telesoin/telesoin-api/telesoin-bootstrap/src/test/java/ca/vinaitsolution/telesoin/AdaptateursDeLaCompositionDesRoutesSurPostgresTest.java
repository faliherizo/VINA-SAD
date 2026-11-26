package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotParametres;
import ca.vinaitsolution.telesoin.domain.plateforme.ValeurDeParametre;
import ca.vinaitsolution.telesoin.domain.profil.DepotProfils;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.route.CompositionDesRoutes;
import ca.vinaitsolution.telesoin.domain.route.CompositionDesRoutes.Categorie;
import ca.vinaitsolution.telesoin.persistance.SurPostgresReel;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Critère 6.1 du Devis (ADR-0119), sur la vraie base : la composition des routes lit la profession au profil, la
 * qualité de prestataire externe au rôle du compte, les deux règles aux paramètres du module « planification » et les
 * professions d'un service à l'attribut « professions » du référentiel des services offerts.
 */
@DisplayName("Composition des routes branchée sur l'existant, sur PostgreSQL (critère 6.1, ADR-0119)")
class AdaptateursDeLaCompositionDesRoutesSurPostgresTest extends SurPostgresReel {

    @Autowired private DepotProfils profils;
    @Autowired private DepotComptes comptes;
    @Autowired private EmpreinteMotDePasse empreintes;
    @Autowired private DepotParametres depotParametres;
    @Autowired private ParametresDEtablissement parametres;
    @Autowired private ConsulterLesReferentiels referentiels;
    @Autowired private JdbcTemplate jdbc;

    private static ContexteAutorisation pilote(IdentifiantEtablissement ici) {
        return new ContexteAutorisation("pilote.routes", ici, Set.of(), Set.of(Role.ROLE_TS_PILOTAGE));
    }

    private static String unique(String prefixe) {
        return prefixe + "." + UUID.randomUUID().toString().substring(0, 8);
    }

    private void compte(IdentifiantEtablissement ici, String identifiant, String identifiantMetier, Role role) {
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, identifiantMetier, ici,
                "Compte d'essai", Set.of(role), empreintes.calculer("Telesoin2026!"), false), Instant.now()));
    }

    private IdentifiantValeur profession(IdentifiantEtablissement ici, String code) {
        return referentiels.referentiel(ici, ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION).parCode(code)
                .map(ValeurDeReferentiel::id).orElseThrow();
    }

    private void regle(IdentifiantEtablissement ici, String cle, String valeur) {
        depotParametres.ajouter(ici, new ValeurDeParametre(new CleDeModule(AdaptateursDeLaCompositionDesRoutes.MODULE),
                cle, valeur, LocalDate.of(2000, 1, 1), "essai", Instant.now()));
    }

    private void reserver(ValeurDeReferentiel service, String professions) {
        jdbc.update("delete from attribut_referentiel where valeur_id = ? and cle = ?", service.id().valeur(),
                AdaptateursDeLaCompositionDesRoutes.ATTRIBUT_PROFESSIONS);
        jdbc.update("insert into attribut_referentiel (valeur_id, cle, valeur) values (?, ?, ?)",
                service.id().valeur(), AdaptateursDeLaCompositionDesRoutes.ATTRIBUT_PROFESSIONS, professions);
    }

    @Test
    @DisplayName("la profession vient du profil; est externe le compte partenaire, par son identifiant comme par son "
            + "identifiant métier; sans profil ni compte, interne et sans profession")
    void categories() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantValeur infirmiere = profession(ici, "INFIRMIERE");
        String declaree = unique("inf.declaree");
        ProfilUtilisateur profil = ProfilUtilisateur.parDefaut(declaree, ici);
        profil.decrire("Infirmière déclarée", infirmiere, null, Instant.now());
        profils.enregistrer(profil);
        compte(ici, declaree, declaree, Role.ROLE_TS_INTERVENANT);
        String externe = unique("ext.eesad");
        String metierExterne = unique("eesad.metier");
        compte(ici, externe, metierExterne, Role.ROLE_TS_PARTENAIRE);
        String inconnu = unique("inf.inconnue");

        Map<String, Categorie> categories = AdaptateursDeLaCompositionDesRoutes.categories(profils, comptes)
                .deChacun(pilote(ici), Set.of(declaree, externe, metierExterne, inconnu));

        assertThat(categories).containsOnly(
                Map.entry(declaree, new Categorie(Optional.of(infirmiere), false)),
                Map.entry(externe, new Categorie(Optional.empty(), true)),
                Map.entry(metierExterne, new Categorie(Optional.empty(), true)),
                Map.entry(inconnu, Categorie.INCONNUE));
    }

    @Test
    @DisplayName("sans paramètre de l'établissement, les routes sont libres : ni profession, ni prestataire distingués")
    void libreParDefaut() {
        IdentifiantEtablissement ici = nouvelEtablissement();

        assertThat(AdaptateursDeLaCompositionDesRoutes.regles(parametres, referentiels).apply(pilote(ici)))
                .isEqualTo(CompositionDesRoutes.LIBRE);
    }

    @Test
    @DisplayName("sans la règle par profession, celle des prestataires externes vaut seule, sans lire les services")
    void sansExternesSeulement() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        regle(ici, AdaptateursDeLaCompositionDesRoutes.PAR_PROFESSION, "false");
        regle(ici, AdaptateursDeLaCompositionDesRoutes.SANS_PRESTATAIRES_EXTERNES, "true");

        assertThat(AdaptateursDeLaCompositionDesRoutes.regles(parametres, referentiels).apply(pilote(ici)))
                .isEqualTo(new CompositionDesRoutes(false, true, Map.of()));
    }

    @Test
    @DisplayName("par profession : un service réserve les professions de son attribut, codes inconnus ignorés; un "
            + "service sans attribut, ou sans code connu, reste ouvert à toutes")
    void parProfession() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        regle(ici, AdaptateursDeLaCompositionDesRoutes.PAR_PROFESSION, "true");
        List<ValeurDeReferentiel> services = referentiels.referentiel(ici, ReferentielsDeLOrganisation.SERVICE_OFFERT)
                .valeurs();
        assertThat(services).as("semence des services offerts").hasSizeGreaterThanOrEqualTo(3);
        ValeurDeReferentiel reserve = services.get(0);
        ValeurDeReferentiel inconnus = services.get(1);
        reserver(reserve, " INFIRMIERE ,INHALOTHERAPEUTE,PAS-UNE-PROFESSION");
        reserver(inconnus, "PAS-UNE-PROFESSION");

        CompositionDesRoutes composition = AdaptateursDeLaCompositionDesRoutes.regles(parametres, referentiels)
                .apply(pilote(ici));

        Referentiel metiers = referentiels.referentiel(ici, ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION);
        assertThat(composition.parProfession()).isTrue();
        assertThat(composition.sansPrestatairesExternes()).isFalse();
        assertThat(composition.professionsParService()).containsOnly(Map.entry(reserve.id(), Set.of(
                metiers.parCode("INFIRMIERE").orElseThrow().id(),
                metiers.parCode("INHALOTHERAPEUTE").orElseThrow().id())));
    }
}
