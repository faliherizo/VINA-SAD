package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.identite.DepotLocataires;
import ca.vinaitsolution.telesoin.domain.identite.Locataire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DisplayName("Inventaire des locataires sur PostgreSQL")
class DepotLocatairesSurPostgresTest extends SurPostgresReel {

    @Autowired
    private DepotLocataires depot;

    /** Code propre à chaque essai : la base est partagée par toutes les classes du socle. */
    private static IdentifiantEtablissement nouveauCode() {
        return new IdentifiantEtablissement("T-" + UUID.randomUUID().toString().substring(0, 8));
    }

    /** PostgreSQL tronque à la microseconde : on compare ce que la base peut rendre. */
    private static Instant maintenant() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    @Test
    @DisplayName("un établissement jamais raccordé est introuvable, sans erreur")
    void introuvable() {
        assertThat(depot.parIdentifiant(nouveauCode())).isEmpty();
    }

    @Test
    @DisplayName("un locataire raccordé se relit à l'identique, région comprise")
    void allerRetour() {
        IdentifiantEtablissement code = nouveauCode();
        Instant raccorde = maintenant();
        depot.enregistrer(Locataire.raccorder(code, "Santé Québec Gaspésie", "Gaspésie", raccorde));

        Locataire relu = depot.parIdentifiant(code).orElseThrow();

        assertThat(relu.identifiant()).isEqualTo(code);
        assertThat(relu.nom()).isEqualTo("Santé Québec Gaspésie");
        assertThat(relu.region()).isEqualTo("Gaspésie");
        assertThat(relu.raccordeA()).isEqualTo(raccorde);
        assertThat(relu.estActif()).isTrue();
    }

    @Test
    @DisplayName("une région absente reste absente, elle n'est pas remplacée par une chaîne vide")
    void regionAbsente() {
        IdentifiantEtablissement code = nouveauCode();
        depot.enregistrer(Locataire.raccorder(code, "Sans région", null, maintenant()));

        assertThat(depot.parIdentifiant(code).orElseThrow().region()).isNull();
    }

    @Test
    @DisplayName("réenregistrer un locataire suspendu met à jour la ligne existante")
    void suspensionPersistee() {
        IdentifiantEtablissement code = nouveauCode();
        Locataire locataire = Locataire.raccorder(code, "Bas-Saint-Laurent", "BSL", maintenant());
        depot.enregistrer(locataire);

        locataire.suspendre();
        depot.enregistrer(locataire);

        assertThat(depot.parIdentifiant(code).orElseThrow().estActif()).isFalse();
        assertThat(depot.tous()).filteredOn(l -> l.identifiant().equals(code)).hasSize(1);
    }

    @Test
    @DisplayName("l'inventaire est trié par nom")
    void tousTriesParNom() {
        depot.enregistrer(Locataire.raccorder(nouveauCode(), "ZZZ dernier", null, maintenant()));
        depot.enregistrer(Locataire.raccorder(nouveauCode(), "AAA premier", null, maintenant()));

        // L'ordre exact dépend de la collation de la base; seul l'ordre relatif des deux noms
        // insérés est garanti par toutes les collations.
        var noms = depot.tous().stream().map(Locataire::nom).toList();
        assertThat(noms.indexOf("AAA premier")).isLessThan(noms.indexOf("ZZZ dernier"));
    }
}
