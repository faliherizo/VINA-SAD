package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.servicerendu.AppelDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConstatDePosition;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.PositionALaConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.PreuveDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.QualiteDuSignataire;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDePosition;
import ca.vinaitsolution.telesoin.domain.servicerendu.SceauDeLaPreuve;
import ca.vinaitsolution.telesoin.domain.servicerendu.SignatureDeLUsager;
import ca.vinaitsolution.telesoin.domain.servicerendu.TraceManuscrite;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * La preuve des mécanismes de confirmation à preuve (critère 7.6, ADR-0103, Liquibase 143), écrite et relue avec la
 * version qu'elle accompagne, dans la transaction de l'adaptateur des services rendus. Une ligne par version; seule la
 * partie de son mécanisme est remplie.
 */
final class PreuvesDeConfirmationJdbc {

    private static final String COLONNES = "version_id, mecanisme, signataire, qualite_du_signataire, trace, "
            + "recapitulatif, fournisseur, empreinte, sceau, horodate, scelle_le, constat_de_position, distance_metres, "
            + "tolerance_metres, arrondi_metres, appele_le, joint, interlocuteur, issue, enveloppe";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    PreuvesDeConfirmationJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    /** Écrit la preuve de cette version; la clé porte déjà l'établissement et l'usager. */
    void inserer(MapSqlParameterSource cle, UUID version, PreuveDeConfirmation preuve) {
        MapSqlParameterSource valeurs = new MapSqlParameterSource(cle.getValues()).addValue("version", version)
                .addValue("mecanisme", preuve.mode().name());
        for (String colonne : COLONNES.split(", ")) {
            if (!valeurs.hasValue(colonne)) {
                valeurs.addValue(colonne, null);
            }
        }
        switch (preuve) {
            case SignatureDeLUsager signee -> valeurs.addValue("signataire", signee.nom())
                    .addValue("qualite_du_signataire", signee.qualite().name())
                    .addValue("trace", signee.trace().map(TraceManuscrite::chemin).orElse(null))
                    .addValue("recapitulatif", signee.recapitulatif())
                    .addValue("fournisseur", signee.sceau().fournisseur())
                    .addValue("empreinte", signee.sceau().empreinte())
                    .addValue("sceau", signee.sceau().signature().orElse(null))
                    .addValue("horodate", signee.sceau().horodate())
                    .addValue("scelle_le", InstantsEnBase.versBase(signee.sceau().scelleLe()))
                    .addValue("enveloppe", signee.enveloppe().orElse(null));
            case PositionALaConfirmation position -> valeurs
                    .addValue("constat_de_position", position.constat().name())
                    .addValue("distance_metres", position.distanceMetres().orElse(null))
                    .addValue("tolerance_metres", position.toleranceMetres())
                    .addValue("arrondi_metres", position.arrondiMetres());
            case AppelDeConfirmation appel -> valeurs.addValue("appele_le", InstantsEnBase.versBase(appel.appeleLe()))
                    .addValue("joint", appel.joint()).addValue("interlocuteur", appel.interlocuteur().orElse(null))
                    .addValue("issue", appel.issue());
        }
        jdbc.update("insert into preuve_de_confirmation (etablissement, usager_id, " + COLONNES + ") values "
                + "(:etablissement, :usager, :version, :mecanisme, :signataire, :qualite_du_signataire, :trace, "
                + ":recapitulatif, :fournisseur, :empreinte, :sceau, :horodate, :scelle_le, :constat_de_position, "
                + ":distance_metres, :tolerance_metres, :arrondi_metres, :appele_le, :joint, :interlocuteur, :issue, "
                + ":enveloppe)", valeurs);
    }

    /** Les preuves des versions de ces services rendus, par version. */
    Map<UUID, PreuveDeConfirmation> desServices(MapSqlParameterSource parametres) {
        Map<UUID, PreuveDeConfirmation> preuves = new HashMap<>();
        jdbc.query("select p." + COLONNES.replace(", ", ", p.") + " from preuve_de_confirmation p "
                + "join service_rendu_version v on v.identifiant = p.version_id where p.etablissement = :etablissement "
                + "and v.service_rendu_id in (:services)", parametres,
                ligne -> {
                    preuves.put(dialecte.lireUuid(ligne, "version_id"), lire(ligne));
                });
        return preuves;
    }

    /** Une preuve écrite avant que le pas ne se règle (Liquibase 147) n'en porte pas : il valait 50 m. */
    private static int arrondi(ResultSet ligne) throws SQLException {
        return Optional.ofNullable(ligne.getObject("arrondi_metres", Integer.class))
                .orElse(ReglesDePosition.ARRONDI_PAR_DEFAUT);
    }

    private static PreuveDeConfirmation lire(ResultSet ligne) throws SQLException {
        return switch (ModeDeConfirmation.valueOf(ligne.getString("mecanisme"))) {
            case SIGNATURE_DE_L_USAGER -> new SignatureDeLUsager(ligne.getString("signataire"),
                    QualiteDuSignataire.valueOf(ligne.getString("qualite_du_signataire")),
                    Optional.ofNullable(ligne.getString("trace")).map(TraceManuscrite::new),
                    ligne.getString("recapitulatif"), new SceauDeLaPreuve(ligne.getString("fournisseur"),
                    ligne.getString("empreinte"), Optional.ofNullable(ligne.getString("sceau")),
                    ligne.getBoolean("horodate"), InstantsEnBase.lire(ligne, "scelle_le")),
                    Optional.ofNullable(ligne.getString("enveloppe")));
            case GEOLOCALISATION -> new PositionALaConfirmation(
                    ConstatDePosition.valueOf(ligne.getString("constat_de_position")),
                    Optional.ofNullable(ligne.getObject("distance_metres", Integer.class)),
                    new ReglesDePosition(ligne.getInt("tolerance_metres"), arrondi(ligne)));
            default -> new AppelDeConfirmation(InstantsEnBase.lire(ligne, "appele_le"), ligne.getBoolean("joint"),
                    Optional.ofNullable(ligne.getString("interlocuteur")), ligne.getString("issue"));
        };
    }
}
