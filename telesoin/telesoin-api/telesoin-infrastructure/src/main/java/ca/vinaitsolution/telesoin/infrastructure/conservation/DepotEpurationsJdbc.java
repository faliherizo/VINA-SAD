package ca.vinaitsolution.telesoin.infrastructure.conservation;

import ca.vinaitsolution.telesoin.domain.conservation.ActionALEcheance;
import ca.vinaitsolution.telesoin.domain.conservation.DecisionDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.DepotEpurations;
import ca.vinaitsolution.telesoin.domain.conservation.ElementDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.IssueDeLEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.ObjetConserve;
import ca.vinaitsolution.telesoin.domain.conservation.PaquetScelle;
import ca.vinaitsolution.telesoin.domain.conservation.PropositionDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.RapportDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.RapportDEpuration.Resultat;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Propositions d'épuration, décisions et rapports d'exécution (Liquibase 082, 131 et 132; ADR-0036, ADR-0091,
 * ADR-0092), en ajout
 * seul : la décision et le rapport s'ajoutent à la proposition, une fois chacun (clés primaires).
 */
@Repository
public class DepotEpurationsJdbc implements DepotEpurations {

    private static final String PROPOSITIONS = "select p.identifiant, p.etablissement, p.proposee_par, p.proposee_a, "
            + "d.approuvee, d.decidee_par, d.decidee_a, d.motif from proposition_d_epuration p "
            + "left join decision_d_epuration d on d.proposition = p.identifiant ";

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public DepotEpurationsJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void proposer(PropositionDEpuration proposition) {
        Consignation consignation = proposition.consignation();
        jdbc.sql("insert into proposition_d_epuration (identifiant, etablissement, proposee_par, proposee_a) "
                        + "values (?, ?, ?, ?)")
                .params(consignation.identifiant(), consignation.etablissement().code(), consignation.par(),
                        Horodatages.versBase(consignation.a()))
                .update();
        List<ElementDEpuration> elements = proposition.elements();
        for (int rang = 1; rang <= elements.size(); rang++) {
            ElementDEpuration element = elements.get(rang - 1);
            jdbc.sql("insert into element_d_epuration (proposition, rang, etablissement, objet, usager, echeance, "
                            + "volume, fondement, categorie_de_piece, a_l_echeance) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
                    .params(consignation.identifiant(), rang, consignation.etablissement().code(),
                            element.objet().name(), element.usager().orElse(null), element.echeance(),
                            element.volume(), element.fondement(),
                            element.categorieDePiece().map(IdentifiantValeur::valeur).orElse(null),
                            element.aLEcheance().name())
                    .update();
        }
    }

    @Override
    @Transactional
    public void decider(PropositionDEpuration decidee) {
        DecisionDEpuration decision = decidee.decision()
                .orElseThrow(() -> new RegleMetierViolee("refus.infrastructure.conservation.proposition-decidee",
                        "Cette proposition n'est pas décidée."));
        try {
            jdbc.sql("insert into decision_d_epuration (proposition, etablissement, approuvee, decidee_par, decidee_a, "
                            + "motif) values (?, ?, ?, ?, ?, ?)")
                    .params(decidee.consignation().identifiant(), decidee.consignation().etablissement().code(),
                            decision.approuvee(), decision.par(), Horodatages.versBase(decision.a()),
                            decision.motif().orElse(null))
                    .update();
        } catch (DuplicateKeyException concurrente) {
            throw new RegleMetierViolee("refus.infrastructure.conservation.proposition-vient-etre-decidee-autre-personne",
                    "Cette proposition vient d'être décidée par une autre personne.");
        }
    }

    @Override
    @Transactional
    public void consigner(RapportDEpuration rapport) {
        jdbc.sql("insert into rapport_d_epuration (proposition, etablissement, executee_par, debut, fin) "
                        + "values (?, ?, ?, ?, ?)")
                .params(rapport.proposition(), rapport.etablissement().code(), rapport.executeePar(),
                        Horodatages.versBase(rapport.debut()), Horodatages.versBase(rapport.fin()))
                .update();
        for (Resultat resultat : rapport.resultats()) {
            jdbc.sql("insert into resultat_d_epuration (proposition, rang, etablissement, issue, detail, instruction, "
                            + "volume) values (?, ?, ?, ?, ?, ?, ?)")
                    .params(rapport.proposition(), resultat.rang(), rapport.etablissement().code(),
                            resultat.issue().name(), resultat.detail(), resultat.instruction().orElse(null),
                            resultat.volume().orElse(null))
                    .update();
            List<UUID> effaces = resultat.effaces();
            for (int ordre = 1; ordre <= effaces.size(); ordre++) {
                jdbc.sql("insert into element_efface_d_epuration (proposition, rang, ordre, etablissement, element) "
                                + "values (?, ?, ?, ?, ?)")
                        .params(rapport.proposition(), resultat.rang(), ordre, rapport.etablissement().code(),
                                effaces.get(ordre - 1))
                        .update();
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<PropositionDEpuration> de(IdentifiantEtablissement etablissement) {
        return jdbc.sql(PROPOSITIONS + "where p.etablissement = ? order by p.proposee_a desc, p.identifiant")
                .params(etablissement.code()).query(this::versDomaine).list();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PropositionDEpuration> proposition(IdentifiantEtablissement etablissement, UUID identifiant) {
        return jdbc.sql(PROPOSITIONS + "where p.etablissement = ? and p.identifiant = ?")
                .params(etablissement.code(), identifiant).query(this::versDomaine).optional();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RapportDEpuration> rapport(IdentifiantEtablissement etablissement, UUID proposition) {
        List<Resultat> resultats = jdbc.sql("select rang, issue, detail, instruction, volume from resultat_d_epuration "
                        + "where etablissement = ? and proposition = ? order by rang")
                .params(etablissement.code(), proposition)
                .query((ligne, rang) -> new Resultat(ligne.getInt("rang"), IssueDeLEpuration.valueOf(ligne.getString("issue")),
                        ligne.getString("detail"), Optional.ofNullable(dialecte.lireUuid(ligne, "instruction")),
                        Optional.ofNullable(ligne.getObject("volume", Long.class)),
                        effaces(etablissement, proposition, ligne.getInt("rang")),
                        paquet(etablissement, proposition, ligne.getInt("rang"), ligne.getString("issue")))).list();
        return jdbc.sql("select executee_par, debut, fin from rapport_d_epuration where etablissement = ? "
                        + "and proposition = ?")
                .params(etablissement.code(), proposition)
                .query((ligne, rang) -> new RapportDEpuration(proposition, etablissement, ligne.getString("executee_par"),
                        Horodatages.depuisBase(ligne, "debut"), Horodatages.depuisBase(ligne, "fin"), resultats))
                .optional();
    }

    /** Le paquet d'un dossier archivé (ADR-0092) : inscrit au registre des archives sous le même rang. */
    private Optional<PaquetScelle> paquet(IdentifiantEtablissement etablissement, UUID proposition, int rang,
                                          String issue) {
        if (!IssueDeLEpuration.ARCHIVE.name().equals(issue)) {
            return Optional.empty();
        }
        return jdbc.sql("select identifiant, nom_du_fichier, format, taille, empreinte, chiffre_pour from element_archive "
                        + "where etablissement = ? and proposition = ? and rang = ?")
                .params(etablissement.code(), proposition, rang)
                .query((ligne, numero) -> new PaquetScelle(dialecte.lireUuid(ligne, "identifiant"),
                        ligne.getString("nom_du_fichier"), ligne.getString("format"), ligne.getLong("taille"),
                        ligne.getString("empreinte"), Optional.ofNullable(ligne.getString("chiffre_pour"))))
                .optional();
    }

    private List<UUID> effaces(IdentifiantEtablissement etablissement, UUID proposition, int rang) {
        return jdbc.sql("select element from element_efface_d_epuration where etablissement = ? and proposition = ? "
                        + "and rang = ? order by ordre")
                .params(etablissement.code(), proposition, rang)
                .query((ligne, n) -> dialecte.lireUuid(ligne, "element")).list();
    }

    private PropositionDEpuration versDomaine(ResultSet ligne, int rang) throws SQLException {
        UUID identifiant = dialecte.lireUuid(ligne, "identifiant");
        IdentifiantEtablissement etablissement = new IdentifiantEtablissement(ligne.getString("etablissement"));
        Optional<DecisionDEpuration> decision = ligne.getString("decidee_par") == null ? Optional.empty()
                : Optional.of(new DecisionDEpuration(ligne.getBoolean("approuvee"), ligne.getString("decidee_par"),
                        Horodatages.depuisBase(ligne, "decidee_a"), Optional.ofNullable(ligne.getString("motif"))));
        return new PropositionDEpuration(new Consignation(identifiant, etablissement, ligne.getString("proposee_par"),
                Horodatages.depuisBase(ligne, "proposee_a")), elements(etablissement, identifiant), decision);
    }

    private List<ElementDEpuration> elements(IdentifiantEtablissement etablissement, UUID proposition) {
        return jdbc.sql("select objet, usager, echeance, volume, fondement, categorie_de_piece, a_l_echeance "
                        + "from element_d_epuration where etablissement = ? and proposition = ? order by rang")
                .params(etablissement.code(), proposition)
                .query((ligne, rang) -> new ElementDEpuration(ObjetConserve.valueOf(ligne.getString("objet")),
                        Optional.ofNullable(dialecte.lireUuid(ligne, "usager")),
                        ligne.getObject("echeance", LocalDate.class), ligne.getLong("volume"),
                        ligne.getString("fondement"),
                                Optional.ofNullable(dialecte.lireUuid(ligne, "categorie_de_piece"))
                        .map(IdentifiantValeur::new), ActionALEcheance.valueOf(ligne.getString("a_l_echeance"))))
                .list();
    }
}
