package ca.vinaitsolution.telesoin.domain.plateforme.vhp;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Une fonctionnalité du manifeste. Son code dit sa hiérarchie : {@code SAD.COMMUNICATION.MESSAGERIE_USAGER} a pour
 * parent {@code SAD.COMMUNICATION}.
 *
 * @param perimetreCertifie la fonctionnalité relève d'un périmètre certifié
 * @param activeParDefaut   ouverte dès l'activation du module
 */
public record FonctionnaliteVhp(String code, String cleNom, boolean perimetreCertifie, boolean activeParDefaut) {

    private static final Pattern CODE = Pattern.compile("[A-Z][A-Z0-9]{1,15}(\\.[A-Z][A-Z0-9_]{0,39}){1,3}");

    public FonctionnaliteVhp {
        if (code == null || !CODE.matcher(code).matches()) {
            throw new ManifesteVhpInvalide("code de fonctionnalité « " + code + " »");
        }
        if (cleNom == null || cleNom.isBlank()) {
            throw new ManifesteVhpInvalide("fonctionnalité " + code + " sans clé de libellé");
        }
    }

    /** La fonctionnalité qui la contient; vide juste sous le module. */
    Optional<String> parent() {
        String contenant = code.substring(0, code.lastIndexOf('.'));
        return contenant.contains(".") ? Optional.of(contenant) : Optional.empty();
    }
}
