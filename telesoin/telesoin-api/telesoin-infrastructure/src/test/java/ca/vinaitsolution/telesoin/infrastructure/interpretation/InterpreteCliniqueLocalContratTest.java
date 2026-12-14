package ca.vinaitsolution.telesoin.infrastructure.interpretation;

import ca.vinaitsolution.telesoin.domain.interpretation.InterpreteClinique;
import org.junit.jupiter.api.DisplayName;

/** Le rédacteur local tient le contrat de l'aide à l'interprétation (US-651). */
@DisplayName("Rédacteur local — contrat de l'aide à l'interprétation (ADR-0020, US-651)")
class InterpreteCliniqueLocalContratTest extends ContratDeLInterpreteClinique {

    @Override
    protected InterpreteClinique interprete() {
        return new InterpreteCliniqueLocal();
    }
}
