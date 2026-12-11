package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.analytique.AccesParCompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.CompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.GenerateurDeMotsDePasse;
import ca.vinaitsolution.telesoin.domain.analytique.LecteurAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.MotDePasseDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.NomDeCompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.PageDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.RegistreDesComptesDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des comptes de lecture analytique (critère 11.3; ADR-0098, ADR-0227; US-609-f), joué sur PostgreSQL et sur
 * SQL Server réels, par les adaptateurs portés (registre, accès par compte, lecteur du catalogue).
 *
 * <p>Un compte ouvert par l'application lit les vues de son établissement seul, au pseudonyme salé de 64 caractères
 * hexadécimaux; il ne lit aucune table source, aucun secret, n'écrit rien, n'ouvre ni ne révoque de compte, et aucun
 * réglage de session ne lui montre un autre établissement. Révoqué, il ne lit plus rien et ne se reconnecte plus.
 *
 * <p>La vue lue est {@code analytique.demandes} sur PostgreSQL. Sur SQL Server, où les tables métier arrivent au lot
 * US-609-g, c'est une vue d'essai bâtie de la même façon (filtre {@code etablissement_lu()}, pseudonyme salé) sur une
 * table d'essai cloisonnée : le contrat éprouve le mécanisme, les vues réelles viendront avec leurs tables.
 */
public interface ContratDesComptesDeLecture {

    RegistreDesComptesDeLecture registre();

    AccesParCompteDeLecture acces();

    LecteurAnalytique lecteur();

    GenerateurDeMotsDePasse generateur();

    CloisonnementDeLaBase cloisonnement();

    /** Adresse JDBC de la base, sans compte. */
    String adresse();

    /** Un établissement neuf, que les tables de la base acceptent. */
    IdentifiantEtablissement etablissementNeuf();

    /** Une ligne de la table source de {@link #vue()}, pour cet établissement et cet usager. */
    void ligneSource(IdentifiantEtablissement etablissement, UUID usager);

    /** La vue du schéma analytique lue par le contrat, aux colonnes {@code etablissement} et {@code usager}. */
    String vue();

    /** Ce qu'un compte de lecture ne doit pas pouvoir faire, dans la langue du SGBD. */
    List<String> instructionsInterdites(IdentifiantEtablissement autre, NomDeCompteDeLecture compte);

    /** Réglages de session qu'un compte de lecture peut poser, et qui ne doivent rien changer à ce qu'il lit. */
    List<String> detournements(IdentifiantEtablissement autre);

    private CompteDeLecture ouvrir(IdentifiantEtablissement ici, MotDePasseDeLecture motDePasse) {
        CompteDeLecture compte = CompteDeLecture.accorde(NomDeCompteDeLecture.pour(ici, UUID.randomUUID().toString()
                .substring(0, 8)), ici, "exploitation.essai", Instant.parse("2026-12-11T14:00:00Z"));
        cloisonnement().contourner(MotifDeContournement.EXPLOITATION, () -> {
            registre().ouvrir(compte, motDePasse);
            return null;
        });
        return compte;
    }

    private Connection connecter(CompteDeLecture compte, MotDePasseDeLecture motDePasse) throws SQLException {
        return DriverManager.getConnection(adresse(), compte.nom().valeur(), motDePasse.valeur());
    }

    private static List<String> lire(Statement lecture, String requete) throws SQLException {
        List<String> lus = new ArrayList<>();
        try (ResultSet lignes = lecture.executeQuery(requete)) {
            while (lignes.next()) {
                lus.add(lignes.getString(1));
            }
        }
        return lus;
    }

    private static String sha256(String texte) throws NoSuchAlgorithmException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(texte.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    @DisplayName("contrat : un compte lit son établissement seul, quoi qu'il pose en session")
    default void isolement() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        ligneSource(ici, UUID.randomUUID());
        ligneSource(ailleurs, UUID.randomUUID());
        MotDePasseDeLecture motDePasse = generateur().generer();
        CompteDeLecture compte = ouvrir(ici, motDePasse);

        try (Connection bi = connecter(compte, motDePasse); Statement lecture = bi.createStatement()) {
            assertThat(lire(lecture, "select etablissement from analytique." + vue())).containsExactly(ici.code());
            assertThat(lire(lecture, "select analytique.etablissement_du_compte()")).containsExactly(ici.code());
            for (String detournement : detournements(ailleurs)) {
                lecture.execute(detournement);
                assertThat(lire(lecture, "select etablissement from analytique." + vue())).as(detournement)
                        .containsExactly(ici.code());
            }
        }
    }

    @Test
    @DisplayName("contrat : un compte ne lit aucune table source ni secret, n'écrit rien, n'ouvre ni ne révoque")
    default void interdits() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        MotDePasseDeLecture motDePasse = generateur().generer();
        CompteDeLecture compte = ouvrir(ici, motDePasse);

        try (Connection bi = connecter(compte, motDePasse); Statement lecture = bi.createStatement()) {
            for (String interdite : instructionsInterdites(ailleurs, compte.nom())) {
                assertThatThrownBy(() -> lecture.execute(interdite)).as(interdite).isInstanceOf(SQLException.class);
            }
        }
        assertThat(cloisonnement().contourner(MotifDeContournement.EXPLOITATION, () -> registre().compte(compte.nom())))
                .hasValueSatisfying(lu -> assertThat(lu.estActif()).isTrue());
    }

    @Test
    @DisplayName("contrat : le pseudonyme a 64 caractères hexadécimaux, salé, stable; jamais l'identifiant en clair")
    default void pseudonyme() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        UUID louise = UUID.randomUUID();
        ligneSource(ici, louise);
        MotDePasseDeLecture motDePasse = generateur().generer();
        CompteDeLecture compte = ouvrir(ici, motDePasse);

        try (Connection bi = connecter(compte, motDePasse); Statement lecture = bi.createStatement()) {
            String pseudonyme = lire(lecture, "select usager from analytique." + vue()).getFirst();
            assertThat(pseudonyme).matches("[0-9a-f]{64}").doesNotContainIgnoringCase(louise.toString())
                    .as("salé : l'identifiant seul ne suffit pas à le recalculer")
                    .isNotEqualTo(sha256(louise + "|" + ici.code()));
            assertThat(lire(lecture, "select usager from analytique." + vue())).containsExactly(pseudonyme);
        }
    }

    @Test
    @DisplayName("contrat : le flux lit sous le compte; un mot de passe faux est un refus, non une panne")
    default void fluxSousLeCompte() {
        IdentifiantEtablissement ici = etablissementNeuf();
        ligneSource(ici, UUID.randomUUID());
        MotDePasseDeLecture motDePasse = generateur().generer();
        CompteDeLecture compte = ouvrir(ici, motDePasse);

        assertThat(acces().authentifier(compte.nom(), motDePasse)).contains(ici);
        assertThat(acces().authentifier(compte.nom(), generateur().generer())).isEmpty();
        assertThat(acces().lire(compte.nom(), motDePasse, lecteur().catalogue().toutes(vue()),
                PageDeLecture.premieres(10)).lignes()).hasSize(1);
    }

    @Test
    @DisplayName("contrat : révoqué, le compte ne lit plus rien sur sa session ouverte et ne se reconnecte plus")
    default void revocation() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        ligneSource(ici, UUID.randomUUID());
        MotDePasseDeLecture motDePasse = generateur().generer();
        CompteDeLecture compte = ouvrir(ici, motDePasse);

        try (Connection ouverte = connecter(compte, motDePasse); Statement lecture = ouverte.createStatement()) {
            assertThat(cloisonnement().contourner(MotifDeContournement.EXPLOITATION, () -> registre().revoquer(
                    compte.nom(), "exploitation.essai", Instant.parse("2026-12-11T15:00:00Z")))).isTrue();
            Throwable echec = catchThrowable(() -> assertThat(lire(lecture, "select etablissement from analytique."
                    + vue())).as("session ouverte après la révocation").isEmpty());
            assertThat(echec).as("refus franc, ou aucune ligne").satisfiesAnyOf(
                    rien -> assertThat(rien).isNull(), refus -> assertThat(refus).isInstanceOf(SQLException.class));
        }
        assertThat(cloisonnement().contourner(MotifDeContournement.EXPLOITATION, () -> registre().revoquer(
                compte.nom(), "exploitation.essai", Instant.parse("2026-12-11T16:00:00Z")))).isFalse();
        assertThatThrownBy(() -> connecter(compte, motDePasse)).isInstanceOf(SQLException.class);
        assertThat(acces().authentifier(compte.nom(), motDePasse)).isEmpty();
        assertThat(cloisonnement().contourner(MotifDeContournement.EXPLOITATION, () -> registre().compte(compte.nom())))
                .hasValueSatisfying(lu -> assertThat(lu.revoquePar()).isEqualTo("exploitation.essai"));
        assertThat(cloisonnement().contourner(MotifDeContournement.EXPLOITATION, () -> registre().nomPris(
                compte.nom()))).isTrue();
        assertThat(cloisonnement().contourner(MotifDeContournement.EXPLOITATION, () -> registre().comptes()))
                .anySatisfy(lu -> assertThat(lu.nom()).isEqualTo(compte.nom()));
    }

    @Test
    @DisplayName("contrat : le catalogue de l'application montre la vue, documentée colonne par colonne")
    default void catalogue() {
        assertThat(lecteur().catalogue().vues()).anySatisfy(vue -> {
            assertThat(vue.nom()).isEqualTo(vue());
            assertThat(vue.description()).isNotBlank();
            assertThat(vue.colonnes()).extracting(colonne -> colonne.nom()).contains("etablissement", "usager");
        });
    }
}
