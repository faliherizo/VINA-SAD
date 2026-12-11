package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.ChiffrementDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.ContenuDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.DepotPaquetsDeDonnees;
import ca.vinaitsolution.telesoin.domain.donnees.EmpreinteDeCle;
import ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.FichierDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.PaquetDeDonnees;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Preuves des paquets produits (FONC-T07) : ajout seul, comme le journal — une preuve qu'on
 * pourrait réécrire ne prouverait rien. Horodatages en UTC, comme le reste du schéma. Un paquet chiffré
 * (ADR-0083) garde aussi la clé de son destinataire et l'empreinte du fichier chiffré remis.
 */
@Repository
public class DepotPaquetsDeDonneesJdbc implements DepotPaquetsDeDonnees {

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public DepotPaquetsDeDonneesJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void enregistrer(PaquetDeDonnees paquet) {
        EnTeteDuPaquet entete = paquet.entete();
        ContenuDuPaquet contenu = paquet.contenu();
        Optional<ChiffrementDuPaquet> chiffrement = paquet.chiffrement();
        jdbc.sql("""
                        insert into paquet_de_donnees
                            (id, etablissement, produit_a, produit_par, version_du_schema, empreinte, octets, demande,
                             cle_du_destinataire, empreinte_chiffree, octets_chiffres)
                        values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """)
                .params(entete.identifiant(), entete.etablissement().code(),
                        LocalDateTime.ofInstant(entete.produitA(), ZoneOffset.UTC), entete.produitPar(),
                        contenu.versionDuSchema(), contenu.empreinte().valeur(), contenu.octets(),
                        paquet.demande().orElse(null),
                        chiffrement.map(chiffre -> chiffre.destinataire().valeur()).orElse(null),
                        chiffrement.map(chiffre -> chiffre.empreinte().valeur()).orElse(null),
                        chiffrement.map(ChiffrementDuPaquet::octets).orElse(null))
                .update();
        for (FichierDuPaquet fichier : contenu.fichiers()) {
            jdbc.sql("insert into paquet_de_donnees_fichier (paquet_id, nom, lignes, octets, empreinte) "
                            + "values (?, ?, ?, ?, ?)")
                    .params(entete.identifiant(), fichier.nom(), fichier.lignes(), fichier.octets(),
                            fichier.empreinte().valeur())
                    .update();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaquetDeDonnees> lister(IdentifiantEtablissement etablissement) {
        return jdbc.sql("""
                        select id, produit_a, produit_par, version_du_schema, empreinte, octets, demande,
                               cle_du_destinataire, empreinte_chiffree, octets_chiffres
                        from paquet_de_donnees where etablissement = ? order by produit_a desc
                        """)
                .param(etablissement.code())
                .query((ligne, rang) -> {
                    UUID identifiant = dialecte.lireUuid(ligne, "id");
                    String cle = ligne.getString("cle_du_destinataire");
                    Optional<ChiffrementDuPaquet> chiffrement = cle == null ? Optional.empty()
                            : Optional.of(new ChiffrementDuPaquet(new EmpreinteDeCle(cle),
                                    new Empreinte(ligne.getString("empreinte_chiffree")),
                                    ligne.getLong("octets_chiffres")));
                    return new PaquetDeDonnees(
                            new EnTeteDuPaquet(identifiant, etablissement,
                                    ligne.getObject("produit_a", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                                    ligne.getString("produit_par")),
                            new ContenuDuPaquet(ligne.getString("version_du_schema"), fichiers(identifiant),
                                    new Empreinte(ligne.getString("empreinte")), ligne.getLong("octets")),
                            Optional.ofNullable(dialecte.lireUuid(ligne, "demande")), chiffrement);
                })
                .list();
    }

    private List<FichierDuPaquet> fichiers(UUID paquet) {
        return jdbc.sql("select nom, lignes, octets, empreinte from paquet_de_donnees_fichier "
                        + "where paquet_id = ? order by nom")
                .param(paquet)
                .query((ligne, rang) -> new FichierDuPaquet(ligne.getString("nom"), ligne.getLong("lignes"),
                        ligne.getLong("octets"), new Empreinte(ligne.getString("empreinte"))))
                .list();
    }
}
