package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Ce qu'une règle exige d'un type de document (critère 4.8 du Devis, ADR-0041) : la signature de
 * l'auteur, et après elle, une cosignature et une approbation, chacune par une autre personne qui tient
 * le rôle d'établissement nommé (code de rôle, DYN-04).
 *
 * <p>Le rôle, et non la profession, décide qui cosigne ou approuve : la profession se déclare au profil
 * par son titulaire et n'est jamais une source d'autorisation; elle est consignée avec la signature, à
 * titre de renseignement.
 *
 * @param signatureRequise  le document est attendu signé : il se montre « à signer » tant qu'il ne l'est pas
 * @param roleCosignataire  code du rôle qui cosigne après l'auteur, s'il en faut un
 * @param roleApprobateur   code du rôle qui approuve en dernier, s'il en faut un
 */
public record ExigencesDeSignature(boolean signatureRequise, Optional<String> roleCosignataire,
                                   Optional<String> roleApprobateur) {

    /** Aucune règle publiée : la signature reste possible, et rien d'autre n'est attendu. */
    public static final ExigencesDeSignature AUCUNE = new ExigencesDeSignature(false, Optional.empty(),
            Optional.empty());

    private static final Pattern CODE_DE_ROLE = Pattern.compile("[A-Z][A-Z0-9_]{1,39}");

    public ExigencesDeSignature {
        roleCosignataire = valider(roleCosignataire);
        roleApprobateur = valider(roleApprobateur);
        if (!signatureRequise && (roleCosignataire.isPresent() || roleApprobateur.isPresent())) {
            throw new RegleMetierViolee("Une cosignature ou une approbation suit la signature de l'auteur : "
                    + "exigez d'abord la signature.");
        }
    }

    private static Optional<String> valider(Optional<String> role) {
        Optional<String> code = Objects.requireNonNullElse(role, Optional.<String>empty())
                .map(String::strip).filter(texte -> !texte.isEmpty());
        if (code.isPresent() && !CODE_DE_ROLE.matcher(code.get()).matches()) {
            throw new RegleMetierViolee("Code de rôle invalide : « %s ».".formatted(code.get()));
        }
        return code;
    }

    /** Le rôle qu'exige cette étape, s'il en faut un; la signature de l'auteur n'en exige aucun. */
    public Optional<String> roleExigePour(Etape etape) {
        return switch (etape) {
            case SIGNATURE -> Optional.empty();
            case COSIGNATURE -> roleCosignataire;
            case APPROBATION -> roleApprobateur;
        };
    }
}
