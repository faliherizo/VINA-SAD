package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Registre des autorisations d'utiliser l'IA d'un établissement (Contrat 10.26, ADR-0016).
 *
 * <p><strong>Règle de continuité.</strong> Les établissements inscrits avant ce registre ont le
 * module d'IA actif (migration 035) sans qu'aucune autorisation n'ait été saisie : en inventer une
 * serait faux, couper l'usage du jour au lendemain romprait un service sans que l'organisme l'ait
 * demandé. Tant que leur registre est <em>vide</em>, l'usage se poursuit et est signalé
 * ({@link SituationDeLIa#ACTIVE_SANS_AUTORISATION_ENREGISTREE}); une nouvelle activation, elle, exige
 * une autorisation. Dès la première inscription, le registre gouverne seul : expiration ou retrait
 * font cesser l'usage.
 */
public final class RegistreDesAutorisationsIa {

    private final IdentifiantEtablissement etablissement;
    private final List<AutorisationIa> autorisations;

    public RegistreDesAutorisationsIa(IdentifiantEtablissement etablissement, List<AutorisationIa> autorisations) {
        if (etablissement == null) {
            throw new AutorisationIaInvalide("Un registre d'autorisations est celui d'un établissement.");
        }
        this.etablissement = etablissement;
        this.autorisations = (autorisations == null ? List.<AutorisationIa>of() : autorisations).stream()
                .sorted(Comparator.comparing((AutorisationIa autorisation) -> autorisation.inscription().a())
                        .reversed())
                .toList();
    }

    public static RegistreDesAutorisationsIa vide(IdentifiantEtablissement etablissement) {
        return new RegistreDesAutorisationsIa(etablissement, List.of());
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    /** Les autorisations, de la plus récemment inscrite à la plus ancienne. */
    public List<AutorisationIa> autorisations() {
        return autorisations;
    }

    public boolean estVide() {
        return autorisations.isEmpty();
    }

    /** L'autorisation en vigueur ce jour-là; s'il y en a plusieurs, celle dont la validité commence le plus tard. */
    public Optional<AutorisationIa> enVigueurLe(LocalDate jour) {
        return autorisations.stream()
                .filter(autorisation -> autorisation.estEnVigueurLe(jour))
                .max(Comparator.comparing(autorisation -> autorisation.termes().periode().du()));
    }

    /** Un module soumis à l'autorisation peut-il servir ce jour-là ? Voir la règle de continuité. */
    public boolean permetLUsageLe(LocalDate jour) {
        return estVide() || enVigueurLe(jour).isPresent();
    }

    /** @throws AutorisationIaRequise si aucune autorisation n'est en vigueur à cette date */
    public void exigerEnVigueurLe(LocalDate jour) {
        if (enVigueurLe(jour).isEmpty()) {
            throw new AutorisationIaRequise(("Aucune autorisation écrite de l'organisme d'utiliser l'IA n'est "
                    + "en vigueur au %s pour « %s » (Contrat 10.26) : inscrivez-la au registre d'abord.")
                    .formatted(jour, etablissement));
        }
    }

    public AutorisationIa autorisation(UUID identifiant) {
        return autorisations.stream()
                .filter(autorisation -> autorisation.identifiant().equals(identifiant))
                .findFirst()
                .orElseThrow(() -> new RessourceIntrouvable(
                        "Aucune autorisation « %s » au registre de « %s ».".formatted(identifiant, etablissement)));
    }

    /** @param moduleActive un module soumis à l'autorisation est activé ce jour-là, autorisé ou non */
    public SituationDeLIa situationLe(LocalDate jour, boolean moduleActive) {
        if (enVigueurLe(jour).isPresent()) {
            return SituationDeLIa.AUTORISEE;
        }
        if (!moduleActive) {
            return SituationDeLIa.NON_AUTORISEE;
        }
        return estVide() ? SituationDeLIa.ACTIVE_SANS_AUTORISATION_ENREGISTREE : SituationDeLIa.SUSPENDUE;
    }
}
