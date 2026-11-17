package ca.vinaitsolution.telesoin.domain.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * L'usager inscrit au registre.
 *
 * <p>Ce qui est vérifié ici est l'exactitude de ce que l'aggrégat restitue : c'est sur ces valeurs
 * que s'affichent les listes de travail et que se rattachent les mesures. Une interversion entre
 * nom et prénom, ou entre usager et établissement, n'a aucune signature visible — l'écran reste
 * plausible, et le suivi part sur la mauvaise personne.
 */
@DisplayName("Usager du registre")
class UsagerTest {

    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final NumeroAssuranceMaladie NAM = new NumeroAssuranceMaladie("LAVJ50010111");
    private static final LocalDate NAISSANCE = LocalDate.of(1950, 1, 1);
    private static final Instant T0 = Instant.parse("2026-08-01T09:00:00Z");

    private static Usager.Identite identite() {
        return new Usager.Identite(NAM, "  Lavoie  ", "  Jean  ", NAISSANCE,
                "  418 555-0101  ", "  jean.lavoie@example.ca  ");
    }

    private static Usager inscrit() {
        return Usager.inscrire(CIUSSS, identite(), SourceUsager.SAISIE_MANUELLE, T0,
                "adm.gagnon");
    }

    @Test
    @DisplayName("il restitue exactement l'identité inscrite")
    void restitueSonIdentite() {
        Usager usager = inscrit();

        assertThat(usager.identifiant()).isNotNull();
        assertThat(usager.etablissement()).isEqualTo(CIUSSS);
        assertThat(usager.nam()).isEqualTo(NAM);
        assertThat(usager.nom()).isEqualTo("Lavoie");
        assertThat(usager.prenom()).isEqualTo("Jean");
        assertThat(usager.dateDeNaissance()).isEqualTo(NAISSANCE);
        assertThat(usager.telephone()).contains("418 555-0101");
        assertThat(usager.courriel()).contains("jean.lavoie@example.ca");
        assertThat(usager.source()).isEqualTo(SourceUsager.SAISIE_MANUELLE);
        assertThat(usager.creeA()).isEqualTo(T0);
        assertThat(usager.creePar()).isEqualTo("adm.gagnon");
    }

    @Test
    @DisplayName("le nom présenté à l'équipe met le nom de famille en tête")
    void nomAffichage() {
        assertThat(inscrit().nomAffichage()).isEqualTo("Lavoie, Jean");
    }

    @Test
    @DisplayName("téléphone et courriel sont facultatifs, et un blanc vaut absence")
    void coordonneesFacultatives() {
        Usager sansCoordonnees = Usager.inscrire(CIUSSS,
                new Usager.Identite(NAM, "Lavoie", "Jean", NAISSANCE, "  ", null),
                SourceUsager.SAISIE_MANUELLE, T0, "adm.gagnon");

        assertThat(sansCoordonnees.telephone()).isEmpty();
        assertThat(sansCoordonnees.courriel()).isEmpty();
    }

    @Test
    @DisplayName("nom et prénom sont obligatoires et tiennent en 120 caractères")
    void nomEtPrenomContraints() {
        /*
         * La borne de 120 est celle de la colonne : dépasser ici produirait une erreur de
         * persistance après coup, sur un usager déjà annoncé comme inscrit à l'intervenante.
         */
        assertThatThrownBy(() -> Usager.inscrire(CIUSSS,
                new Usager.Identite(NAM, " ", "Jean", NAISSANCE, null, null),
                SourceUsager.SAISIE_MANUELLE, T0, "adm.gagnon"))
                .isInstanceOf(RegleMetierViolee.class);

        String cent20 = "L".repeat(120);
        Usager limite = Usager.inscrire(CIUSSS,
                new Usager.Identite(NAM, cent20, "Jean", NAISSANCE, null, null),
                SourceUsager.SAISIE_MANUELLE, T0, "adm.gagnon");
        assertThat(limite.nom())
                .as("cent vingt caractères exactement passent : la borne est un maximum")
                .hasSize(120);

        assertThatThrownBy(() -> Usager.inscrire(CIUSSS,
                new Usager.Identite(NAM, "L".repeat(121), "Jean", NAISSANCE, null, null),
                SourceUsager.SAISIE_MANUELLE, T0, "adm.gagnon"))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("120");
    }

    @Test
    @DisplayName("reconstitué, il retrouve son identifiant, sa source et sa date de création")
    void reconstituerRestitueLEtat() {
        IdentifiantUsager identifiant = new IdentifiantUsager(UUID.randomUUID());

        Usager recharge = Usager.reconstituer(identifiant, CIUSSS, identite(),
                SourceUsager.FICHIER, T0, "adm.gagnon", T0.plusSeconds(600));

        assertThat(recharge.identifiant()).isEqualTo(identifiant);
        assertThat(recharge.etablissement()).isEqualTo(CIUSSS);
        assertThat(recharge.source()).isEqualTo(SourceUsager.FICHIER);
        assertThat(recharge.creeA()).isEqualTo(T0);
        assertThat(recharge.creePar()).isEqualTo("adm.gagnon");
        assertThat(recharge.nom()).isEqualTo("Lavoie");
    }

    @Test
    @DisplayName("reconstitué sans source connue, il est réputé saisi à la main")
    void reconstituerSansSource() {
        /*
         * Les usagers antérieurs à la traçabilité de la source n'en ont pas. Les compter comme
         * importés fausserait le décompte des imports dans la reddition de comptes.
         */
        Usager recharge = Usager.reconstituer(new IdentifiantUsager(UUID.randomUUID()), CIUSSS,
                identite(), null, T0, "adm.gagnon", T0);

        assertThat(recharge.source()).isEqualTo(SourceUsager.SAISIE_MANUELLE);
    }
}
