package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.domain.identite.CoffreDeSecrets;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import java.util.Optional;
import java.util.function.UnaryOperator;

/**
 * Secrets fournis par l'environnement du processus (ADR-0025).
 *
 * <p>L'orchestrateur (Kubernetes, Azure Container Apps) les injecte depuis le coffre de
 * l'exploitant : la plateforme ne les lit jamais d'ailleurs, ne les écrit nulle part, et un secret
 * renouvelé dans le coffre prend effet au redémarrage suivant.
 *
 * <p>La lecture de l'environnement est injectée plutôt qu'appelée : les essais fournissent leur
 * propre environnement sans toucher à celui de la JVM.
 */
public class CoffreParVariablesDEnvironnement implements CoffreDeSecrets {

    private final UnaryOperator<String> environnement;

    public CoffreParVariablesDEnvironnement(UnaryOperator<String> environnement) {
        this.environnement = environnement;
    }

    @Override
    public Optional<String> reveler(ReferenceDeSecret reference) {
        return Optional.ofNullable(environnement.apply(reference.nomDeVariable())).filter(valeur -> !valeur.isBlank());
    }
}
