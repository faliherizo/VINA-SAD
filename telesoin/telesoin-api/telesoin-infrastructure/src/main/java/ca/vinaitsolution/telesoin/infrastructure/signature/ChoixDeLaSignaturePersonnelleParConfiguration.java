package ca.vinaitsolution.telesoin.infrastructure.signature;

import ca.vinaitsolution.telesoin.application.signature.ChoixDeLaSignaturePersonnelle;
import ca.vinaitsolution.telesoin.application.signature.ReglageDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.NiveauDeSignature;
import java.util.Map;
import java.util.Optional;

/**
 * La signature personnelle tirée de la configuration de l'environnement (ADR-0126) : par code d'établissement, le
 * fournisseur qui l'exige ({@code telesoin.signature-electronique.personnelle.par-etablissement.<code>}), et le niveau
 * exigé ({@code …personnelle.niveau}, renforcé par défaut; {@code …personnelle.niveau-par-etablissement.<code>}). Un
 * établissement qui n'y figure pas garde le sceau des actes (ADR-0093) : c'est le comportement par défaut.
 */
public final class ChoixDeLaSignaturePersonnelleParConfiguration implements ChoixDeLaSignaturePersonnelle {

    private final Map<String, String> parEtablissement;
    private final NiveauDeSignature niveau;
    private final Map<String, String> niveaux;
    private final Map<String, String> origines;

    /**
     * @param origines l'origine de l'interface intégrée, par fournisseur
     */
    public ChoixDeLaSignaturePersonnelleParConfiguration(Map<String, String> parEtablissement, NiveauDeSignature niveau,
                                                         Map<String, String> niveaux, Map<String, String> origines) {
        this.parEtablissement = Map.copyOf(parEtablissement);
        this.niveau = niveau;
        this.niveaux = Map.copyOf(niveaux);
        this.origines = Map.copyOf(origines);
        parEtablissement.values().stream().filter(fournisseur -> !origines.containsKey(fournisseur)).findFirst()
                .ifPresent(fournisseur -> {
                    throw new IllegalStateException("Signature personnelle « %s » exigée, mais ce fournisseur n'est pas "
                            .formatted(fournisseur) + "configuré (ADR-0126).");
                });
    }

    @Override
    public Optional<ReglageDeSignaturePersonnelle> pour(IdentifiantEtablissement etablissement) {
        return Optional.ofNullable(parEtablissement.get(etablissement.code())).map(fournisseur ->
                new ReglageDeSignaturePersonnelle(fournisseur, Optional.ofNullable(niveaux.get(etablissement.code()))
                        .map(NiveauDeSignature::new).orElse(niveau), origines.get(fournisseur)));
    }
}
