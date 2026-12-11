package ca.vinaitsolution.telesoin.infrastructure.travaux;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.travaux.AnnonceDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.DepotFenetresDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.EnvironnementDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.FenetreDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.PlageDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.PorteeDesTravaux;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fenêtres de travaux planifiés (Liquibase 231; ADR-0187). Une fenêtre s'inscrit avec sa portée, puis ne change que
 * par son annulation; sur PostgreSQL, la base refuse elle-même tout autre changement et tout retrait.
 *
 * <p>La portée est cloisonnée par établissement (ADR-0090) : sous la session d'une personne, une fenêtre ne montre que
 * l'établissement de celle-ci; l'exploitation, hors cloisonnement, les voit tous.
 */
@Repository
public class DepotFenetresDeTravauxJdbc implements DepotFenetresDeTravaux {

    private static final String FENETRES = "select identifiant, environnement, debut, fin, toute_la_plateforme, motif, "
            + "motif_en, urgente, exclue_du_calcul, annoncee_par, annoncee_a, annulee_par, annulee_a "
            + "from fenetre_de_travaux ";

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public DepotFenetresDeTravauxJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FenetreDeTravaux> toutes() {
        Map<UUID, Set<IdentifiantEtablissement>> portees = portees();
        return jdbc.sql(FENETRES + "order by debut desc, identifiant")
                .query((ligne, rang) -> versDomaine(ligne, portees)).list().stream()
                .flatMap(Optional::stream).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FenetreDeTravaux> parIdentifiant(UUID identifiant) {
        Map<UUID, Set<IdentifiantEtablissement>> portees = portees();
        return jdbc.sql(FENETRES + "where identifiant = :fenetre").param("fenetre", identifiant)
                .query((ligne, rang) -> versDomaine(ligne, portees)).optional().flatMap(fenetre -> fenetre);
    }

    @Override
    @Transactional
    public void enregistrer(FenetreDeTravaux fenetre) {
        Optional<FenetreDeTravaux.Signature> annulation = fenetre.annulee();
        int annulees = jdbc.sql("update fenetre_de_travaux set annulee_par = :par, annulee_a = :a "
                        + "where identifiant = :fenetre and annulee_a is null")
                .param("par", annulation.map(FenetreDeTravaux.Signature::par).orElse(null))
                .param("a", annulation.map(signature -> versBase(signature.a())).orElse(null))
                .param("fenetre", fenetre.identifiant())
                .update();
        if (annulees == 0 && annulation.isEmpty()) {
            inscrire(fenetre);
        }
    }

    private void inscrire(FenetreDeTravaux fenetre) {
        AnnonceDeTravaux annonce = fenetre.annonce();
        Map<String, Object> valeurs = new LinkedHashMap<>();
        valeurs.put("identifiant", fenetre.identifiant());
        valeurs.put("environnement", annonce.environnement().name());
        valeurs.put("debut", versBase(annonce.plage().debut()));
        valeurs.put("fin", versBase(annonce.plage().fin()));
        valeurs.put("touteLaPlateforme", annonce.portee().touteLaPlateforme());
        valeurs.put("motif", annonce.motif().enFrancais());
        valeurs.put("motifEn", annonce.motif().enAnglais());
        valeurs.put("urgente", annonce.regime().urgente());
        valeurs.put("exclue", annonce.regime().exclueDuCalcul());
        valeurs.put("par", fenetre.annoncee().par());
        valeurs.put("a", versBase(fenetre.annoncee().a()));
        jdbc.sql("insert into fenetre_de_travaux (identifiant, environnement, debut, fin, toute_la_plateforme, motif, "
                + "motif_en, urgente, exclue_du_calcul, annoncee_par, annoncee_a) values (:identifiant, "
                + ":environnement, :debut, :fin, :touteLaPlateforme, :motif, :motifEn, :urgente, :exclue, :par, :a)")
                .params(valeurs).update();
        for (IdentifiantEtablissement etablissement : annonce.portee().etablissements()) {
            jdbc.sql("insert into fenetre_de_travaux_portee (fenetre, etablissement) values (?, ?)")
                    .params(fenetre.identifiant(), etablissement.code()).update();
        }
    }

    private Map<UUID, Set<IdentifiantEtablissement>> portees() {
        Map<UUID, Set<IdentifiantEtablissement>> parFenetre = new HashMap<>();
        jdbc.sql("select fenetre, etablissement from fenetre_de_travaux_portee").query((ResultSet ligne) -> {
            parFenetre.computeIfAbsent(dialecte.lireUuid(ligne, "fenetre"), cle -> new HashSet<>())
                    .add(new IdentifiantEtablissement(ligne.getString("etablissement")));
        });
        return parFenetre;
    }

    /**
     * Vide si la fenêtre ne nomme, sous le cloisonnement de la session, aucun établissement visible : elle touche
     * d'autres établissements que celui de la personne, et ne la regarde pas.
     */
    private Optional<FenetreDeTravaux> versDomaine(ResultSet ligne,
                                                          Map<UUID, Set<IdentifiantEtablissement>> portees)
            throws SQLException {
        UUID identifiant = dialecte.lireUuid(ligne, "identifiant");
        boolean touteLaPlateforme = ligne.getBoolean("toute_la_plateforme");
        if (!touteLaPlateforme && !portees.containsKey(identifiant)) {
            return Optional.empty();
        }
        AnnonceDeTravaux annonce = new AnnonceDeTravaux(
                EnvironnementDesTravaux.valueOf(ligne.getString("environnement")),
                new PlageDeTravaux(depuisBase(ligne, "debut"), depuisBase(ligne, "fin")),
                new PorteeDesTravaux(touteLaPlateforme, portees.getOrDefault(identifiant, Set.of())),
                new AnnonceDeTravaux.Motif(ligne.getString("motif"), ligne.getString("motif_en")),
                new AnnonceDeTravaux.Regime(ligne.getBoolean("urgente"), ligne.getBoolean("exclue_du_calcul")));
        String annuleePar = ligne.getString("annulee_par");
        return Optional.of(new FenetreDeTravaux(identifiant, annonce,
                new FenetreDeTravaux.Signature(ligne.getString("annoncee_par"), depuisBase(ligne, "annoncee_a")),
                annuleePar == null ? null : new FenetreDeTravaux.Signature(annuleePar, depuisBase(ligne, "annulee_a"))));
    }

    /* Les instants s'inscrivent en UTC, sans fuseau, comme dans le reste du schéma. */
    private static LocalDateTime versBase(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant depuisBase(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }
}
