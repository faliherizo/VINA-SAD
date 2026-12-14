package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.usager.SuivisDesFiches;
import ca.vinaitsolution.telesoin.domain.identite.DepotSuspensionsDeComptes;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** US-645 — le contrat {@link ContratDuCycleDeVieDuCompte} sur Oracle réel. */
@DisplayName("Cycle de vie du compte de l'usager sur Oracle : contrat commun aux SGBD")
class CycleDeVieDuCompteSurOracleTest extends ContratJpaSurOracle implements ContratDuCycleDeVieDuCompte {

    @Autowired private DepotSuspensionsDeComptes suspensions;
    @Autowired private SuivisDesFiches suivis;

    @Override
    public DepotSuspensionsDeComptes suspensions() {
        return sousLaPortee(DepotSuspensionsDeComptes.class, suspensions);
    }

    @Override
    public SuivisDesFiches suivis() {
        return sousLaPortee(SuivisDesFiches.class, suivis);
    }
}
