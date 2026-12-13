package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotConfigurationsDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.LocataireEntra;
import ca.vinaitsolution.telesoin.domain.identite.MethodeDAuthentificationDuClient;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.net.URI;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Fournisseurs d'identités des établissements (Liquibase 072 et 384; ADR-0025, ADR-0249). */
@Repository
public class DepotConfigurationsDeFederationJdbc implements DepotConfigurationsDeFederation {

    private static final String SELECTION = "select etablissement, libelle, emetteur, identifiant_client, "
            + "reference_secret, revendication_identifiant, portees, approbation_attributs, mfa_exigee, active, "
            + "modifiee_par, modifiee_a, methode_client, locataire, lire_groupes from federation_etablissement";

    private final JdbcClient jdbc;

    public DepotConfigurationsDeFederationJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ConfigurationDeFederation> de(IdentifiantEtablissement etablissement) {
        return jdbc.sql(SELECTION + " where etablissement = ?").params(etablissement.code())
                .query(DepotConfigurationsDeFederationJdbc::versDomaine).optional();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConfigurationDeFederation> actives() {
        return jdbc.sql(SELECTION + " where active order by etablissement")
                .query(DepotConfigurationsDeFederationJdbc::versDomaine).list();
    }

    /**
     * Modifie la ligne de l'établissement, ou l'insère s'il n'en a pas.
     *
     * <p>Mise à jour plutôt que suppression puis insertion : aucune ligne de la plateforme ne
     * s'efface hors destruction sur instruction (FONC-T02), et l'auteur de chaque modification est
     * de toute façon au journal ({@code ADMINISTRER_LA_FEDERATION}).
     */
    @Override
    @Transactional
    public void enregistrer(ConfigurationDeFederation configuration) {
        Object[] valeurs = {configuration.libelle(), configuration.emetteur().toString(),
                configuration.identifiantClient(), configuration.secret().valeur(),
                configuration.revendicationDIdentifiant(), String.join(" ", configuration.portees()),
                configuration.approbationDesAttributs(), configuration.mfaExigeeDuFournisseur(),
                configuration.active(), configuration.modifieePar(),
                LocalDateTime.ofInstant(configuration.modifieeA(), ZoneOffset.UTC),
                configuration.methodeDuClient().name(),
                configuration.locataire() == null ? null : configuration.locataire().valeur(),
                configuration.lireLesGroupes(), configuration.etablissement().code()};
        int modifiees = jdbc.sql("update federation_etablissement set libelle = ?, emetteur = ?, "
                        + "identifiant_client = ?, reference_secret = ?, revendication_identifiant = ?, portees = ?, "
                        + "approbation_attributs = ?, mfa_exigee = ?, active = ?, modifiee_par = ?, modifiee_a = ?, "
                        + "methode_client = ?, locataire = ?, lire_groupes = ? where etablissement = ?")
                .params(valeurs).update();
        if (modifiees == 0) {
            jdbc.sql("insert into federation_etablissement (libelle, emetteur, identifiant_client, reference_secret, "
                            + "revendication_identifiant, portees, approbation_attributs, mfa_exigee, active, "
                            + "modifiee_par, modifiee_a, methode_client, locataire, lire_groupes, etablissement) "
                            + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
                    .params(valeurs).update();
        }
    }

    private static ConfigurationDeFederation versDomaine(ResultSet ligne, int rang) throws SQLException {
        String portees = ligne.getString("portees");
        return new ConfigurationDeFederation(new IdentifiantEtablissement(ligne.getString("etablissement")),
                ligne.getString("libelle"), URI.create(ligne.getString("emetteur")),
                ligne.getString("identifiant_client"), new ReferenceDeSecret(ligne.getString("reference_secret")),
                ligne.getString("revendication_identifiant"),
                portees.isBlank() ? List.of() : Arrays.asList(portees.split(" ")),
                ligne.getString("approbation_attributs"), ligne.getBoolean("mfa_exigee"), ligne.getBoolean("active"),
                ligne.getString("modifiee_par"),
                ligne.getObject("modifiee_a", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                MethodeDAuthentificationDuClient.valueOf(ligne.getString("methode_client")),
                LocataireEntra.ouAucun(ligne.getString("locataire")), ligne.getBoolean("lire_groupes"));
    }
}
