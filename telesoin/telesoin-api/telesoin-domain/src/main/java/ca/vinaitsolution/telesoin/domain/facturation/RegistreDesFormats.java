package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Les formats d'import d'un établissement (critère 9.1, ADR-0110) : leurs versions, leurs essais et ce qui a été mis
 * en vigueur, du plus ancien au plus récent. Le format d'un prestataire l'emporte sur celui de l'établissement, qui
 * l'emporte sur le format livré.
 */
public record RegistreDesFormats(List<FormatDeFacture> versions, List<EssaiDeFormat> essais,
                                 List<MiseEnVigueurDeFormat> misesEnVigueur) {

    /** Qui change le format en vigueur, pourquoi et quand. */
    public record Geste(UUID identifiant, String motif, String par, Instant le) {
    }

    public RegistreDesFormats {
        versions = List.copyOf(versions);
        essais = List.copyOf(essais);
        misesEnVigueur = List.copyOf(misesEnVigueur);
    }

    public static RegistreDesFormats vide() {
        return new RegistreDesFormats(List.of(), List.of(), List.of());
    }

    public int prochainNumero(Optional<UUID> prestataire) {
        return versions.stream().filter(version -> version.prestataire().equals(prestataire))
                .mapToInt(FormatDeFacture::numero).max().orElse(0) + 1;
    }

    public FormatDeFacture version(UUID identifiant) {
        return versions.stream().filter(version -> version.identifiant().equals(identifiant)).findFirst()
                .orElseThrow(() -> new RessourceIntrouvable("refus.domaine.facturation.version-format-introuvable",
                        "Version de format introuvable."));
    }

    /** La version qui lit les factures de ce prestataire; aucune : le format livré. */
    public Optional<FormatDeFacture> enVigueur(UUID prestataire) {
        return propre(Optional.of(prestataire)).or(() -> propre(Optional.empty()));
    }

    public boolean estEnVigueur(FormatDeFacture version) {
        return propre(version.prestataire()).filter(version::equals).isPresent();
    }

    public boolean estEssayee(FormatDeFacture version) {
        return essais.stream().anyMatch(essai -> essai.format().equals(version.identifiant()) && essai.reussi());
    }

    /** L'activation d'une version, essayée avec succès et qui n'est pas déjà en vigueur. */
    public MiseEnVigueurDeFormat activer(UUID identifiant, Geste geste) {
        FormatDeFacture version = version(identifiant);
        if (!estEssayee(version)) {
            throw new RegleMetierViolee("refus.domaine.facturation.version-active-apres-essai-blanc-reussi-fichier",
                    "Une version ne s'active qu'après un essai à blanc réussi sur un fichier.");
        }
        if (estEnVigueur(version)) {
            throw new RegleMetierViolee("refus.domaine.facturation.version-deja-vigueur",
                    "Cette version est déjà en vigueur.");
        }
        return new MiseEnVigueurDeFormat(geste.identifiant(), version.prestataire(), Optional.of(identifiant),
                geste.motif(), geste.par(), geste.le());
    }

    /** Le retour au format hérité, s'il y en a un propre à quitter. */
    public MiseEnVigueurDeFormat retablir(Optional<UUID> prestataire, Geste geste) {
        if (propre(prestataire).isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.facturation.aucun-format-propre-vigueur-ici-format-herite",
                    "Aucun format propre n'est en vigueur ici : le format hérité l'est déjà.");
        }
        return new MiseEnVigueurDeFormat(geste.identifiant(), prestataire, Optional.empty(), geste.motif(),
                geste.par(), geste.le());
    }

    private Optional<FormatDeFacture> propre(Optional<UUID> prestataire) {
        return misesEnVigueur.stream().filter(mise -> mise.prestataire().equals(prestataire))
                .reduce((ancienne, recente) -> recente).flatMap(MiseEnVigueurDeFormat::format).map(this::version);
    }
}
