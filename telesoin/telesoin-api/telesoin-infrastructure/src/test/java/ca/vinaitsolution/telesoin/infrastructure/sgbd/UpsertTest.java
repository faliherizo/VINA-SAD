package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Upsert : description unique, rédigée par chaque dialecte (US-609-e, ADR-0226)")
class UpsertTest {

    private static final DialectePostgres POSTGRES = new DialectePostgres();
    private static final DialecteSqlServer SQL_SERVER = new DialecteSqlServer();

    private static final Upsert IGNORER = Upsert.dans("lieu_localise").colonne("etablissement", ":etab")
            .colonne("adresse", ":adresse").colonne("latitude", ":lat").surLaCle("etablissement", "adresse")
            .neRienFaire();

    @Test
    @DisplayName("ignorer sur une clé : on conflict (clé) do nothing / merge sans branche « présente »")
    void ignorerSurUneCle() {
        assertThat(POSTGRES.upsert(IGNORER)).isEqualTo("insert into lieu_localise (etablissement, adresse, "
                + "latitude) values (:etab, :adresse, :lat) on conflict (etablissement, adresse) do nothing");
        assertThat(SQL_SERVER.upsert(IGNORER)).isEqualTo("merge lieu_localise with (updlock, holdlock) as cible "
                + "using (select recue.etablissement, recue.adresse, recue.latitude, "
                + "isnull(gabarit.etablissement, recue.etablissement) as [typee.etablissement], "
                + "isnull(gabarit.adresse, recue.adresse) as [typee.adresse] "
                + "from (select :etab as etablissement, :adresse as adresse, :lat as latitude) as recue "
                + "left join lieu_localise as gabarit on 1 = 0) as source on "
                + "(cible.etablissement = source.[typee.etablissement] "
                + "and source.[typee.etablissement] = source.etablissement "
                + "and cible.adresse = source.[typee.adresse] and source.[typee.adresse] = source.adresse) "
                + "when not matched then insert (etablissement, adresse, latitude) "
                + "values (source.etablissement, source.adresse, source.latitude);");
    }

    @Test
    @DisplayName("remplacer : excluded sur PostgreSQL, source sur SQL Server; la clé n'est jamais réécrite")
    void remplacer() {
        Upsert jeton = Upsert.dans("jeton_d_appareil").colonne("etablissement", "?").colonne("jeton", "?")
                .colonne("utilisateur", "?").colonne("plateforme", "?").surLaCle("etablissement", "jeton")
                .remplacer("utilisateur", "plateforme");

        assertThat(POSTGRES.upsert(jeton)).isEqualTo("insert into jeton_d_appareil (etablissement, jeton, "
                + "utilisateur, plateforme) values (?, ?, ?, ?) on conflict (etablissement, jeton) do update set "
                + "utilisateur = excluded.utilisateur, plateforme = excluded.plateforme");
        assertThat(SQL_SERVER.upsert(jeton)).startsWith("merge jeton_d_appareil with (updlock, holdlock) as cible "
                + "using (select recue.etablissement, recue.jeton, recue.utilisateur, recue.plateforme, ")
                .endsWith("when matched then update set utilisateur = source.utilisateur, "
                + "plateforme = source.plateforme when not matched then insert (etablissement, jeton, utilisateur, "
                + "plateforme) values (source.etablissement, source.jeton, source.utilisateur, source.plateforme);");
    }

    @Test
    @DisplayName("incrémenter et renvoyer : returning / output inserted, entier écrit dans le code admis")
    void incrementerEtRenvoyer() {
        Upsert compteur = Upsert.dans("compteur_de_billets").colonne("annee", "?").colonne("dernier", "1")
                .surLaCle("annee").incrementer("dernier").renvoyer("dernier");

        assertThat(POSTGRES.upsert(compteur)).isEqualTo("insert into compteur_de_billets (annee, dernier) "
                + "values (?, 1) on conflict (annee) do update set dernier = compteur_de_billets.dernier + 1 "
                + "returning dernier");
        assertThat(SQL_SERVER.upsert(compteur)).isEqualTo("merge compteur_de_billets with (updlock, holdlock) as cible "
                + "using (select recue.annee, recue.dernier, isnull(gabarit.annee, recue.annee) as [typee.annee] "
                + "from (select ? as annee, 1 as dernier) as recue left join compteur_de_billets as gabarit on 1 = 0) "
                + "as source on (cible.annee = source.[typee.annee] and source.[typee.annee] = source.annee) "
                + "when matched then update set dernier = cible.dernier + 1 when not matched then insert (annee, "
                + "dernier) values (source.annee, source.dernier) output inserted.dernier;");
    }

    @Test
    @DisplayName("SQL Server : chaque paramètre écrit une fois, chaque clé convertie une fois au type de sa colonne")
    void sqlServerTypeLesClesSansDupliquerLesParametres() {
        Upsert fil = Upsert.dans("essai.fil").colonne("identifiant", "?").colonne("etablissement", "?")
                .colonne("equipe_id", "?").surChaqueCle(List.of("identifiant", "etablissement"),
                        List.of("etablissement", "equipe_id")).neRienFaire();

        String sql = SQL_SERVER.upsert(fil);

        assertThat(sql.chars().filter(caractere -> caractere == '?').count()).isEqualTo(3);
        assertThat(sql.split("isnull\\(gabarit\\.etablissement", -1)).hasSize(2);
        assertThat(sql).contains("left join essai.fil as gabarit on 1 = 0) as source");
    }

    @Test
    @DisplayName("sur une contrainte nommée : PostgreSQL la nomme, SQL Server compare ses colonnes")
    void surUneContrainte() {
        Upsert message = Upsert.dans("message_d_interface").colonne("identifiant", ":id").colonne("flux", ":flux")
                .surLaContrainte("uq_provenance", "flux").neRienFaire();

        assertThat(POSTGRES.upsert(message)).isEqualTo("insert into message_d_interface (identifiant, flux) "
                + "values (:id, :flux) on conflict on constraint uq_provenance do nothing");
        assertThat(SQL_SERVER.upsert(message)).contains("on (cible.flux = source.[typee.flux] and source.[typee.flux] "
                + "= source.flux) when not matched");
    }

    @Test
    @DisplayName("sur chaque clé : on conflict sans cible / un « not exists » ponctuel par clé, sans « or »; schéma admis")
    void surChaqueCle() {
        Upsert fil = Upsert.dans("essai.fil").colonne("identifiant", ":id").colonne("etablissement", ":etab")
                .colonne("equipe_id", ":equipe")
                .surChaqueCle(List.of("identifiant"), List.of("etablissement", "equipe_id")).neRienFaire();

        assertThat(POSTGRES.upsert(fil)).isEqualTo("insert into essai.fil (identifiant, etablissement, "
                + "equipe_id) values (:id, :etab, :equipe) on conflict do nothing");
        assertThat(SQL_SERVER.upsert(fil)).isEqualTo("insert into essai.fil (identifiant, etablissement, equipe_id) "
                + "select source.identifiant, source.etablissement, source.equipe_id "
                + "from (select recue.identifiant, recue.etablissement, recue.equipe_id, "
                + "isnull(gabarit.identifiant, recue.identifiant) as [typee.identifiant], "
                + "isnull(gabarit.etablissement, recue.etablissement) as [typee.etablissement], "
                + "isnull(gabarit.equipe_id, recue.equipe_id) as [typee.equipe_id] "
                + "from (select :id as identifiant, :etab as etablissement, :equipe as equipe_id) as recue "
                + "left join essai.fil as gabarit on 1 = 0) as source "
                + "where not exists (select 1 from essai.fil as cible with (updlock, holdlock) "
                + "where (cible.identifiant = source.[typee.identifiant] "
                + "and source.[typee.identifiant] = source.identifiant)) "
                + "and not exists (select 1 from essai.fil as cible with (updlock, holdlock) "
                + "where (cible.etablissement = source.[typee.etablissement] "
                + "and source.[typee.etablissement] = source.etablissement "
                + "and cible.equipe_id = source.[typee.equipe_id] and source.[typee.equipe_id] = source.equipe_id));");
        assertThat(SQL_SERVER.upsert(fil)).doesNotContain(" or ").doesNotContain("merge");
    }

    @Test
    @DisplayName("sur chaque clé, colonne renvoyée : output inserted avant le select, comme returning après values")
    void surChaqueCleRenvoyee() {
        Upsert fil = Upsert.dans("fil").colonne("identifiant", "?").colonne("etablissement", "?")
                .surChaqueCle(List.of("identifiant"), List.of("etablissement")).neRienFaire().renvoyer("identifiant");

        assertThat(SQL_SERVER.upsert(fil)).startsWith("insert into fil (identifiant, etablissement) "
                + "output inserted.identifiant select source.identifiant, source.etablissement from ");
    }

    @Test
    @DisplayName("sur chaque clé, une seule clé nommée : le merge de la clé unique, recherche déjà ponctuelle")
    void surUneSeuleCleNommee() {
        Upsert amorce = Upsert.dans("tete").colonne("etablissement", ":etab").colonne("rang", "0")
                .surChaqueCle(List.of("etablissement")).neRienFaire();

        assertThat(SQL_SERVER.upsert(amorce)).isEqualTo(SQL_SERVER.upsert(Upsert.dans("tete")
                .colonne("etablissement", ":etab").colonne("rang", "0").surLaCle("etablissement").neRienFaire()));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "x; drop table t", "'texte'", "now()", ":", ":1a", "1234567890", "? or 1=1"})
    @DisplayName("une valeur qui n'est ni paramètre lié ni entier est refusée : rien ne se concatène")
    void valeurRefusee(String valeur) {
        assertThatThrownBy(() -> Upsert.dans("t").colonne("c", valeur)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("valeur");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "t;", "a.b.c", "t t", "1t", "\"t\""})
    @DisplayName("un nom de table mal formé est refusé")
    void tableRefusee(String table) {
        assertThatThrownBy(() -> Upsert.dans(table)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("table");
    }

    @Test
    @DisplayName("colonne, contrainte et colonne renvoyée mal formées sont refusées")
    void nomsRefuses() {
        Upsert.Insertion insertion = Upsert.dans("t").colonne("a", "?");

        assertThatThrownBy(() -> insertion.colonne("b c", "?")).hasMessageContaining("colonne");
        assertThatThrownBy(() -> insertion.surLaContrainte("x;y", "a")).hasMessageContaining("contrainte");
        assertThatThrownBy(() -> insertion.surLaCle("a").incrementer("a-b")).hasMessageContaining("colonne");
        assertThatThrownBy(() -> insertion.surLaCle("a").neRienFaire().renvoyer("")).hasMessageContaining("colonne");
    }

    @Test
    @DisplayName("une colonne insérée deux fois, ou une insertion sans colonne, est refusée")
    void colonnesMalFormees() {
        assertThatThrownBy(() -> Upsert.dans("t").colonne("a", "?").colonne("a", "?"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("deux fois");
        assertThatThrownBy(() -> Upsert.dans("t").surLaCle("a")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> Upsert.dans("t").surLaContrainte("u", "a")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> Upsert.dans("t").surChaqueCle(List.of("a")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("une clé vide, ou qui nomme une colonne non insérée, est refusée : SQL Server n'aurait rien à comparer")
    void cleMalFormee() {
        Upsert.Insertion insertion = Upsert.dans("t").colonne("a", "?").colonne("b", "?");

        assertThatThrownBy(insertion::surLaCle).hasMessageContaining("Clé vide");
        assertThatThrownBy(() -> insertion.surLaCle("a", "z")).hasMessageContaining("n'est pas insérée");
        assertThatThrownBy(insertion::surChaqueCle).hasMessageContaining("Aucune clé");
        assertThatThrownBy(() -> insertion.surChaqueCle(List.of("a"), List.of())).hasMessageContaining("Clé vide");
        assertThat(POSTGRES.upsert(insertion.surLaCle("a", "a").neRienFaire())).contains("on conflict (a) do nothing");
    }

    @Test
    @DisplayName("remplacer exige des colonnes insérées hors de la clé")
    void remplacementMalForme() {
        Upsert.Conflit conflit = Upsert.dans("t").colonne("a", "?").colonne("b", "?").surLaCle("a");

        assertThatThrownBy(conflit::remplacer).hasMessageContaining("Aucune colonne à remplacer");
        assertThatThrownBy(() -> conflit.remplacer("a")).hasMessageContaining("hors de la clé");
        assertThatThrownBy(() -> conflit.remplacer("z")).hasMessageContaining("hors de la clé");
    }

    @Test
    @DisplayName("une seule colonne renvoyée")
    void uneSeuleColonneRenvoyee() {
        Upsert renvoie = Upsert.dans("t").colonne("a", "?").surLaCle("a").neRienFaire().renvoyer("a");

        assertThatThrownBy(() -> renvoie.renvoyer("a")).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("renvoie déjà");
        assertThat(POSTGRES.upsert(renvoie)).endsWith("do nothing returning a");
        assertThat(SQL_SERVER.upsert(renvoie)).endsWith("values (source.a) output inserted.a;");
    }
}
