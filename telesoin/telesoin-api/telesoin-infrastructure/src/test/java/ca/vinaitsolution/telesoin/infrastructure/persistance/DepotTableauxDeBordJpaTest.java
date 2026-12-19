package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.analytique.AgregatDeMesure;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeRapport;
import ca.vinaitsolution.telesoin.domain.analytique.GranulariteDeRegroupement;
import ca.vinaitsolution.telesoin.domain.analytique.MesureDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.RegroupementDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.TuileDeTableau;
import ca.vinaitsolution.telesoin.domain.analytique.TypeDeGraphique;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** La forme rangée des tuiles; le dépôt lui-même est éprouvé sur PostgreSQL (TableauxDeBordSurPostgresTest). */
@DisplayName("Tuiles de tableau de bord rangées en JSON et relues à l'identique (critère 11.3, ADR-0139)")
class DepotTableauxDeBordJpaTest {

    private final ObjectMapper json = JsonMapper.builderWithJackson2Defaults().build();

    private TuileDeTableau allerRetour(TuileDeTableau tuile) throws Exception {
        String texte = json.writeValueAsString(DepotTableauxDeBordJpa.TuileEnregistree.de(tuile));
        return json.readValue(texte, DepotTableauxDeBordJpa.TuileEnregistree.class).versLeDomaine();
    }

    @Test
    @DisplayName("une tuile regroupée et filtrée se relit à l'identique")
    void regroupee() throws Exception {
        TuileDeTableau tuile = new TuileDeTableau("Délai moyen par mois", new DefinitionDeGraphique("demandes",
                TypeDeGraphique.LIGNES, new MesureDeGraphique(AgregatDeMesure.MOYENNE, "heures"),
                new RegroupementDeGraphique("recue_a", GranulariteDeRegroupement.MOIS),
                List.of(new DefinitionDeRapport.Filtre("etat", OperateurDeFiltre.EGAL, "FERMEE"))));
        assertThat(allerRetour(tuile)).isEqualTo(tuile);
    }

    @Test
    @DisplayName("un indicateur, sans regroupement ni filtre, se relit à l'identique, même sans liste de filtres rangée")
    void indicateur() throws Exception {
        TuileDeTableau tuile = new TuileDeTableau("Demandes", new DefinitionDeGraphique("demandes",
                TypeDeGraphique.INDICATEUR, MesureDeGraphique.compte(), null, List.of()));
        assertThat(allerRetour(tuile)).isEqualTo(tuile);
        assertThat(new DepotTableauxDeBordJpa.TuileEnregistree("Demandes", "demandes", "INDICATEUR", "COMPTE", null,
                null, null, null).versLeDomaine()).isEqualTo(tuile);
    }
}
