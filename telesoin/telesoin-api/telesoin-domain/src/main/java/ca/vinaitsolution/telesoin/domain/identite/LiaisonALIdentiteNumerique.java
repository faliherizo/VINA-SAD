package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * Le lien entre une identité citoyenne ({@code iss} + {@code sub}, ADR-0158) et le compte d'un usager ou d'un proche,
 * dans un établissement (US-649, ADR-0264).
 *
 * <p>Établi <strong>à l'activation seulement</strong> : la personne a d'abord prouvé l'invitation (lien, code de
 * remise, date de naissance), puis s'est authentifiée chez le fournisseur citoyen. Jamais à la volée à la connexion, et
 * jamais par un attribut (NAM, date de naissance) que le fournisseur transmettrait : sans cette règle, une identité
 * gouvernementale ouvrirait un dossier de santé sur la foi d'un rapprochement.
 *
 * <p>Une personne a autant de liaisons que d'établissements où elle a activé un compte : chacune ne vaut que dans le
 * sien. Distincte de {@link LiaisonInstitutionnelle} : la porte du personnel ne la lit jamais.
 */
public record LiaisonALIdentiteNumerique(IdentifiantEtablissement etablissement, SujetInstitutionnel sujet,
                                         String compte, Instant lieeA) {

    public LiaisonALIdentiteNumerique {
        if (etablissement == null || sujet == null || compte == null || compte.isBlank() || lieeA == null) {
            throw new RegleMetierViolee("refus.domaine.identite.liaison-identite-numerique-complete",
                    "Une liaison à l'identité numérique nomme son établissement, l'identité attestée, le compte lié et "
                    + "son instant.");
        }
    }
}
