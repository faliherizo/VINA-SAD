package ca.vinaitsolution.telesoin.domain.alerte;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

/**
 * Ce qui a déclenché une alerte : la règle, la valeur observée et le seuil qui s'appliquait.
 *
 * <p>Objet valeur immuable regroupant les données du déclenchement, plutôt qu'une longue liste de
 * paramètres passés à {@link Alerte#generer}. Il porte notamment le {@code seuilApplique}, qui est
 * <strong>recopié</strong> dans l'alerte et jamais relu depuis le paramétrage courant.
 */
public record SignalementAlerte(
        IdentifiantUsager usager,
        IdentifiantEtablissement etablissement,
        String codeRegle,
        String motif,
        NiveauAlerte niveau,
        Parametre parametre,
        BigDecimal valeurDeclenchante,
        Seuil seuilApplique,
        int numeroVersionSeuils,
        UUID mesureDeclenchante,
        IdentifiantEquipe equipeResponsable) {

    public SignalementAlerte {
        if (usager == null || etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.alerte.signalement-porte-toujours-son-usager-son",
                    "Un signalement porte toujours son usager et son établissement.");
        }
        if (codeRegle == null || codeRegle.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.alerte.signalement-porte-toujours-code-regle-produit",
                    "Un signalement porte toujours le code de la règle qui l'a produit.");
        }
        if (niveau == null || parametre == null) {
            throw new RegleMetierViolee("refus.domaine.alerte.niveau-parametre-observe-obligatoires",
                    "Le niveau et le paramètre observé sont obligatoires.");
        }
    }

    public Optional<Seuil> seuilEventuel() {
        return Optional.ofNullable(seuilApplique);
    }
}
