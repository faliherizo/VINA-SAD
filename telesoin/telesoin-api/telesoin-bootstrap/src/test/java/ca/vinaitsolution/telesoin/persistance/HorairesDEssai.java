package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Une ligne dans chaque table des horaires (Liquibase 080, ADR-0033), pour que l'export complet et la
 * destruction de fin de contrat s'éprouvent sur elles : une version d'horaire, son quart, sa pause et son
 * secteur, une exception et sa plage, une absence annulée.
 *
 * <p>La valeur de type d'absence est insérée ici plutôt que semée : sa clé étrangère éprouve l'ordre de
 * la destruction.
 */
final class HorairesDEssai {

    private HorairesDEssai() {
    }

    static void peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, String marque) {
        String ici = etablissement.code();
        String intervenant = "intervenant-" + marque;
        LocalDateTime consigne = LocalDateTime.of(2027, 1, 10, 9, 0);
        UUID horaire = UUID.randomUUID();
        jdbc.update("insert into horaire_type (identifiant, etablissement, intervenant, version, date_effet, auteur, "
                + "consigne_a) values (?, ?, ?, 1, ?, ?, ?)", horaire, ici, intervenant, LocalDate.of(2027, 1, 11),
                "auteur-" + marque, consigne);
        UUID quart = UUID.randomUUID();
        jdbc.update("insert into horaire_type_quart (identifiant, horaire_id, etablissement, rang, jour, debut, fin) "
                + "values (?, ?, ?, 1, 1, ?, ?)", quart, horaire, ici, LocalTime.of(8, 0), LocalTime.of(16, 0));
        jdbc.update("insert into horaire_type_pause (identifiant, quart_id, etablissement, rang, debut, fin) "
                + "values (?, ?, ?, 1, ?, ?)", UUID.randomUUID(), quart, ici, LocalTime.of(12, 0), LocalTime.of(12, 30));
        jdbc.update("insert into horaire_type_secteur (identifiant, horaire_id, etablissement, code_territoire) "
                + "values (?, ?, ?, ?)", UUID.randomUUID(), horaire, ici, "SECTEUR-" + marque);
        UUID exception = UUID.randomUUID();
        jdbc.update("insert into horaire_exception (identifiant, etablissement, intervenant, date_visee, motif, auteur, "
                + "consigne_a) values (?, ?, ?, ?, ?, ?, ?)", exception, ici, intervenant, LocalDate.of(2027, 1, 12),
                "exception-" + marque, "auteur-" + marque, consigne);
        jdbc.update("insert into horaire_exception_plage (identifiant, exception_id, etablissement, rang, debut, fin) "
                + "values (?, ?, ?, 1, ?, ?)", UUID.randomUUID(), exception, ici, LocalTime.of(6, 0), LocalTime.of(10, 0));
        UUID type = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, 'type-d-absence', ?, null, 99, true)", type, ici, ("ABSENCE-" + marque).toUpperCase());
        jdbc.update("insert into absence_intervenant (identifiant, etablissement, intervenant, type_valeur_id, debut, fin, "
                + "motif, declaree_par, declaree_a, annulee_par, annulee_a, motif_annulation) values (?, ?, ?, ?, ?, ?, "
                + "?, ?, ?, ?, ?, ?)", UUID.randomUUID(), ici, intervenant, type, consigne, consigne.plusHours(2),
                "absence-" + marque, "auteur-" + marque, consigne, "auteur-" + marque, consigne.plusHours(1),
                "annulation-" + marque);
    }
}
