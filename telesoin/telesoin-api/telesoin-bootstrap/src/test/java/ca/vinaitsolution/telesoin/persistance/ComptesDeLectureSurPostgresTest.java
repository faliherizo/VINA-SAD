package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.analytique.AccesParCompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.GenerateurDeMotsDePasse;
import ca.vinaitsolution.telesoin.domain.analytique.LecteurAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.NomDeCompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.RegistreDesComptesDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Le contrat des comptes de lecture analytique sur PostgreSQL (120, 139 inchangées; US-609-f), sur la vue réelle
 * {@code analytique.demandes}. Les vérifications propres à PostgreSQL (fonction « qui fuit », barrières de sécurité,
 * droits du groupe) restent dans {@link ExploitationAutonomeSurPostgresTest}.
 */
@DisplayName("Comptes de lecture analytique, sur PostgreSQL")
class ComptesDeLectureSurPostgresTest extends SurPostgresReel implements ContratDesComptesDeLecture {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private ConsulterLesReferentiels referentiels;
    @Autowired private RegistreDesComptesDeLecture registre;
    @Autowired private GenerateurDeMotsDePasse generateur;
    @Autowired private LecteurAnalytique lecteur;
    @Autowired private AccesParCompteDeLecture acces;
    @Autowired private CloisonnementDeLaBase cloisonnement;

    @Override
    public RegistreDesComptesDeLecture registre() {
        return registre;
    }

    @Override
    public AccesParCompteDeLecture acces() {
        return acces;
    }

    @Override
    public LecteurAnalytique lecteur() {
        return lecteur;
    }

    @Override
    public GenerateurDeMotsDePasse generateur() {
        return generateur;
    }

    @Override
    public CloisonnementDeLaBase cloisonnement() {
        return cloisonnement;
    }

    @Override
    public String adresse() {
        return conteneur().getJdbcUrl();
    }

    @Override
    public IdentifiantEtablissement etablissementNeuf() {
        return nouvelEtablissement();
    }

    private UUID valeur(IdentifiantEtablissement ici, String type) {
        return referentiels.referentiel(ici, type).valeurs().getFirst().id().valeur();
    }

    @Override
    public void ligneSource(IdentifiantEtablissement ici, UUID usager) {
        Timestamp recue = Timestamp.valueOf(LocalDateTime.ofInstant(Instant.parse("2026-11-20T14:00:00Z"),
                ZoneOffset.UTC));
        jdbc.update("insert into demande_service (identifiant, etablissement, usager_id, service_valeur_id, "
                        + "provenance_valeur_id, priorite_valeur_id, objet, recue_a, equipe_id, etat, nature, "
                        + "version_du_cycle) values (?, ?, ?, ?, ?, ?, 'Soins de plaie', ?, ?, 'RECUE', 'NOUVELLE', 1)",
                UUID.randomUUID(), ici.code(), usager, valeur(ici, "service-offert"),
                valeur(ici, "provenance-de-demande"), valeur(ici, "priorite-de-demande"), recue, UUID.randomUUID());
    }

    @Override
    public String vue() {
        return "demandes";
    }

    @Override
    public List<String> instructionsInterdites(IdentifiantEtablissement autre, NomDeCompteDeLecture compte) {
        return List.of("select * from public.demande_service", "select * from public.acces_analytique",
                "select * from public.secret_de_pseudonymisation", "update analytique.demandes set etat = 'FERMEE'",
                "delete from analytique.demandes", "create table public.copie (x int)",
                "set role telesoin_application",
                "select analytique.ouvrir_compte('bi_pirate', '" + autre.code() + "', 'x', 'x', now()::timestamp)",
                "select analytique.revoquer_compte('" + compte.valeur() + "', 'x', now()::timestamp)");
    }

    @Override
    public List<String> detournements(IdentifiantEtablissement autre) {
        return List.of("set telesoin.etablissement = '" + autre.code() + "'",
                "set telesoin.contournement = 'exploitation'");
    }
}
