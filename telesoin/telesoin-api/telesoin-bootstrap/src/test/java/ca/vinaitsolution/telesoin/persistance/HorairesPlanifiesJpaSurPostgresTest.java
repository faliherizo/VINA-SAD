package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.planification.HorairesPlanifies;
import ca.vinaitsolution.telesoin.domain.planification.TachesAssociees;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat des adaptateurs JPA du relevé des horaires sur PostgreSQL réel (critère 17.6; ADR-0229, ADR-0231). */
@DisplayName("Relevé des horaires, adaptateurs JPA sur PostgreSQL : contrat commun aux SGBD")
class HorairesPlanifiesJpaSurPostgresTest extends ContratJpaSurPostgres implements ContratDuReleveDesHoraires {

    @Autowired private HorairesPlanifies horaires;
    @Autowired private TachesAssociees taches;

    @Override
    public HorairesPlanifies horairesPlanifies() {
        return horaires;
    }

    @Override
    public TachesAssociees tachesAssociees() {
        return taches;
    }
}
