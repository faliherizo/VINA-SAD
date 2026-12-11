package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.billetterie.BilletDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.Billetterie;
import ca.vinaitsolution.telesoin.domain.billetterie.CategorieDeDemande;
import ca.vinaitsolution.telesoin.domain.billetterie.EvenementDuBillet;
import ca.vinaitsolution.telesoin.domain.billetterie.Geste;
import ca.vinaitsolution.telesoin.domain.billetterie.NatureDeLEvenement;
import ca.vinaitsolution.telesoin.domain.billetterie.NumeroDeReference;
import ca.vinaitsolution.telesoin.domain.billetterie.OccurrenceDIncident;
import ca.vinaitsolution.telesoin.domain.billetterie.Ouverture;
import ca.vinaitsolution.telesoin.domain.billetterie.PrioriteDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.SaisieDeLaDemande;
import ca.vinaitsolution.telesoin.domain.billetterie.SuiviDesBillets;
import ca.vinaitsolution.telesoin.domain.incident.EmpreinteDAlerte;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Upsert;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Billetterie du soutien sur PostgreSQL (Liquibase 145, ADR-0105) : une ligne par demande, son historique en ajout
 * seul, et un compteur par année pour les numéros de référence.
 *
 * <p>Le numéro se réserve sous le verrou de la ligne de l'année (un {@link Upsert} qui incrémente et renvoie) : deux
 * ouvertures simultanées n'obtiennent jamais le même rang. Un fait porte son rang dans l'historique : deux gestes
 * simultanés sur une même demande se heurtent à l'unicité (demande, rang), et le second est refusé plutôt que de
 * s'écrire sur un état qu'il n'a pas lu.
 *
 * <p>Une demande de la supervision n'a pas d'établissement : elle est commune, lisible sous la sécurité au niveau des
 * lignes, mais ne s'écrit que hors cloisonnement — sous le motif {@link MotifDeContournement#EXPLOITATION}, celui du
 * soutien de la plateforme (ADR-0090).
 */
@Repository
public class BilletterieJdbc implements Billetterie, SuiviDesBillets {

    private static final String COLONNES = """
            select identifiant, numero, etablissement, categorie, objet, description, gravite_declaree,
                   incident_empreinte, incident_debut_a, incident_alerte, incident_resume
            from billet_de_soutien
            """;

    private static final Upsert RESERVER = Upsert.dans("compteur_de_billets").colonne("annee", "?")
            .colonne("dernier", "1").surLaCle("annee").incrementer("dernier").renvoyer("dernier");
    private static final Upsert FAIT = Upsert.dans("evenement_de_billet").colonne("identifiant", "?")
            .colonne("billet", "?").colonne("etablissement", "?").colonne("rang", "?").colonne("nature", "?")
            .colonne("auteur", "?").colonne("survenu_a", "?").colonne("texte", "?").colonne("interne", "?")
            .colonne("priorite", "?").surLaCle("identifiant").neRienFaire();

    private final JdbcClient jdbc;
    private final CloisonnementDeLaBase cloisonnement;
    private final DialecteSql dialecte;

    public BilletterieJdbc(JdbcClient jdbc, CloisonnementDeLaBase cloisonnement, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.cloisonnement = cloisonnement;
        this.dialecte = dialecte;
    }

    @Override
    @Transactional
    public NumeroDeReference reserverUnNumero(int annee) {
        Integer rang = jdbc.sql(dialecte.upsert(RESERVER))
                .param(annee).query(Integer.class).single();
        return NumeroDeReference.de(annee, rang);
    }

    @Override
    @Transactional
    public void ouvrir(BilletDeSoutien billet) {
        ecrire(billet, () -> {
            Optional<OccurrenceDIncident> incident = billet.incident();
            SaisieDeLaDemande saisie = billet.saisie();
            jdbc.sql("""
                            insert into billet_de_soutien (identifiant, numero, etablissement, categorie, objet,
                                description, gravite_declaree, ouvert_a, incident_empreinte, incident_debut_a,
                                incident_alerte, incident_resume)
                            values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """)
                    .params(billet.identifiant(), billet.numero().valeur(), etablissement(billet),
                            saisie.categorie().name(), saisie.objet(), saisie.description(),
                            saisie.graviteDeclaree().name(), utc(billet.ouvertA()),
                            incident.map(occurrence -> occurrence.empreinte().valeur()).orElse(null),
                            incident.map(occurrence -> utc(occurrence.debutA())).orElse(null),
                            incident.map(OccurrenceDIncident::alerte).orElse(null),
                            incident.map(OccurrenceDIncident::resume).orElse(null))
                    .update();
            List<EvenementDuBillet> faits = billet.evenements();
            for (int rang = 0; rang < faits.size(); rang++) {
                inserer(billet, faits.get(rang), rang);
            }
        });
    }

    @Override
    @Transactional
    public void consigner(BilletDeSoutien billet) {
        ecrire(billet, () -> inserer(billet, billet.dernier(), billet.evenements().size() - 1));
    }

    private void inserer(BilletDeSoutien billet, EvenementDuBillet fait, int rang) {
        jdbc.sql(dialecte.upsert(FAIT))
                .params(fait.identifiant(), billet.identifiant(), etablissement(billet), rang, fait.nature().name(),
                        fait.auteur(), utc(fait.survenuA()), fait.texte(), fait.interne(),
                        fait.priorite().map(Enum::name).orElse(null))
                .update();
    }

    /* Une demande de la supervision, commune, ne s'écrit que hors cloisonnement, sous le motif nommé. */
    private void ecrire(BilletDeSoutien billet, Runnable ecriture) {
        if (billet.etablissement().isPresent()) {
            ecriture.run();
            return;
        }
        cloisonnement.contourner(MotifDeContournement.EXPLOITATION, () -> {
            ecriture.run();
            return null;
        });
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BilletDeSoutien> billet(UUID identifiant) {
        return charger("where identifiant = :valeur", Map.of("valeur", identifiant)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<BilletDeSoutien> ouvertesPourLAlerte(EmpreinteDAlerte empreinte) {
        return charger("where incident_empreinte = :valeur", Map.of("valeur", empreinte.valeur()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<BilletDeSoutien> de(IdentifiantEtablissement etablissement) {
        return charger("where etablissement = :valeur", Map.of("valeur", etablissement.code()));
    }

    /*
     * Une demande est fermée quand sa dernière fermeture suit sa dernière réouverture : après une fermeture, seule une
     * réouverture change son état (les faits de la supervision ne le changent pas).
     */
    @Override
    @Transactional(readOnly = true)
    public List<BilletDeSoutien> nonFermees() {
        return charger("""
                where coalesce((select max(f.rang) from evenement_de_billet f
                                where f.billet = billet_de_soutien.identifiant and f.nature = 'FERMETURE'), -1)
                    < coalesce((select max(r.rang) from evenement_de_billet r
                                where r.billet = billet_de_soutien.identifiant and r.nature = 'REOUVERTURE'), 0)
                """, Map.of());
    }

    @Override
    @Transactional(readOnly = true)
    public List<BilletDeSoutien> ouvertesPendant(FenetreTemporelle periode) {
        return charger("where ouvert_a between :debut and :fin",
                Map.of("debut", utc(periode.debut()), "fin", utc(periode.fin())));
    }

    private List<BilletDeSoutien> charger(String filtre, Map<String, Object> parametres) {
        return completer(jdbc.sql(COLONNES + filtre + " order by ouvert_a desc, numero desc").params(parametres)
                .query(this::entete).list());
    }

    private List<BilletDeSoutien> completer(List<Entete> entetes) {
        if (entetes.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<EvenementDuBillet>> faits = new LinkedHashMap<>();
        entetes.forEach(entete -> faits.put(entete.identifiant(), new ArrayList<>()));
        jdbc.sql("""
                        select billet, identifiant, nature, auteur, survenu_a, texte, interne, priorite
                        from evenement_de_billet where billet in (:billets) order by billet, rang
                        """)
                .param("billets", List.copyOf(faits.keySet()))
                .query((ligne, rang) -> {
                    faits.get(dialecte.lireUuid(ligne, "billet")).add(fait(ligne));
                    return null;
                }).list();
        return entetes.stream().map(entete -> entete.billet(faits.get(entete.identifiant()))).toList();
    }

    /** La ligne d'une demande, avant son historique. */
    private record Entete(UUID identifiant, NumeroDeReference numero, Optional<IdentifiantEtablissement> etablissement,
                          SaisieDeLaDemande saisie, Optional<OccurrenceDIncident> incident) {

        BilletDeSoutien billet(List<EvenementDuBillet> faits) {
            EvenementDuBillet ouverture = faits.getFirst();
            return new BilletDeSoutien(new Ouverture(identifiant, numero, new Geste(ouverture.identifiant(),
                    ouverture.auteur(), ouverture.survenuA())), etablissement, saisie, incident, faits);
        }
    }

    private Entete entete(ResultSet ligne, int rang) throws SQLException {
        String empreinte = ligne.getString("incident_empreinte");
        Optional<OccurrenceDIncident> incident = empreinte == null ? Optional.empty()
                : Optional.of(new OccurrenceDIncident(new EmpreinteDAlerte(empreinte),
                        instant(ligne, "incident_debut_a"), ligne.getString("incident_alerte"),
                        ligne.getString("incident_resume")));
        return new Entete(dialecte.lireUuid(ligne, "identifiant"), new NumeroDeReference(ligne.getString("numero")),
                Optional.ofNullable(ligne.getString("etablissement")).map(IdentifiantEtablissement::new),
                new SaisieDeLaDemande(CategorieDeDemande.valueOf(ligne.getString("categorie")),
                        ligne.getString("objet"), ligne.getString("description"),
                        PrioriteDeSoutien.valueOf(ligne.getString("gravite_declaree"))),
                incident);
    }

    private EvenementDuBillet fait(ResultSet ligne) throws SQLException {
        return new EvenementDuBillet(dialecte.lireUuid(ligne, "identifiant"),
                NatureDeLEvenement.valueOf(ligne.getString("nature")), ligne.getString("auteur"),
                instant(ligne, "survenu_a"), ligne.getString("texte"), ligne.getBoolean("interne"),
                Optional.ofNullable(ligne.getString("priorite")).map(PrioriteDeSoutien::valueOf));
    }

    private static String etablissement(BilletDeSoutien billet) {
        return billet.etablissement().map(IdentifiantEtablissement::code).orElse(null);
    }

    private static Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
