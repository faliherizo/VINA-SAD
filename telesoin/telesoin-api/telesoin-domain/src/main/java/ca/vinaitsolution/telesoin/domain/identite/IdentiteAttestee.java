package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Ce qu'un jeton d'identité validé atteste — et rien de plus (devis 18.2).
 *
 * <p>Ni nom, ni courriel, ni rôle : les habilitations viennent du compte, jamais du jeton. Les groupes ne sont lus que
 * si l'établissement l'a demandé avec l'approbation de l'organisme, et ne font que <em>proposer</em> un rôle à la
 * première connexion, que l'administration confirme (ADR-0249).
 *
 * @param identifiant   la valeur de la revendication de rattachement (par exemple l'UPN), qui ne sert qu'à retrouver
 *                      le compte à la première connexion; mise en minuscules, comme l'identifiant de connexion
 * @param sujet         l'identité stable ({@code iss} + {@code sub}) qui fait foi ensuite (ADR-0158)
 * @param authentifieeA instant de l'authentification chez le fournisseur ({@code auth_time}), s'il
 *                      le dit
 * @param mfaAttestee   le jeton atteste une authentification multifacteur
 * @param attributs     {@code tid}, {@code oid} et groupes du jeton Entra ID, conservés ou lus sans jamais identifier
 * @param garantie      le niveau de garantie attesté ({@code acr}, OpenID Connect Core 1.0, § 2), ou {@code null} :
 *                      seule la fédération citoyenne le compare à son échelle (US-649, ADR-0264)
 */
public record IdentiteAttestee(String identifiant, SujetInstitutionnel sujet, Instant authentifieeA,
                               boolean mfaAttestee, AttributsDuLocataire attributs, String garantie) {

    /** Longueur au-delà de laquelle un niveau de garantie n'est pas retenu : il n'atteindrait de toute façon rien. */
    static final int LONGUEUR_MAXIMALE_DE_LA_GARANTIE = 128;

    /**
     * Ce qu'un jeton Entra ID dit de plus, et qui ne sert jamais à identifier (ADR-0249) : le locataire ({@code tid})
     * et l'objet ({@code oid}) se conservent avec la liaison pour rapprocher les comptes lors d'un éventuel
     * provisionnement; les groupes ne font que proposer un rôle à la première connexion.
     *
     * @param locataire {@code tid}, ou {@code null}
     * @param objet     {@code oid}, ou {@code null}
     * @param groupes   identifiants des groupes, vide si non lus
     */
    public record AttributsDuLocataire(String locataire, String objet, List<String> groupes) {

        public static final AttributsDuLocataire AUCUN = new AttributsDuLocataire(null, null, List.of());

        private static final int LONGUEUR_MAXIMALE = 64;

        public AttributsDuLocataire {
            locataire = borne(locataire);
            objet = borne(objet);
            groupes = groupes == null ? List.of() : groupes.stream()
                    .filter(groupe -> groupe != null && !groupe.isBlank() && groupe.length() <= LONGUEUR_MAXIMALE)
                    .distinct().toList();
        }

        /** Une valeur hors forme (vide, trop longue) n'est pas conservée : elle ne sert de toute façon qu'à rapprocher. */
        private static String borne(String valeur) {
            return valeur == null || valeur.isBlank() || valeur.length() > LONGUEUR_MAXIMALE ? null : valeur.strip();
        }
    }

    /** Sans attribut de locataire : un fournisseur qui n'est pas Entra ID, ou un jeton qui n'en dit rien. */
    public IdentiteAttestee(String identifiant, SujetInstitutionnel sujet, Instant authentifieeA, boolean mfaAttestee) {
        this(identifiant, sujet, authentifieeA, mfaAttestee, AttributsDuLocataire.AUCUN, null);
    }

    /** Sans niveau de garantie attesté : la fédération du personnel ne le lit pas. */
    public IdentiteAttestee(String identifiant, SujetInstitutionnel sujet, Instant authentifieeA, boolean mfaAttestee,
                            AttributsDuLocataire attributs) {
        this(identifiant, sujet, authentifieeA, mfaAttestee, attributs, null);
    }

    public IdentiteAttestee {
        if (identifiant == null || identifiant.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.identite.identite-attestee-porte-identifiant",
                    "Une identité attestée porte un identifiant.");
        }
        if (sujet == null) {
            throw new RegleMetierViolee("refus.domaine.identite.identite-attestee-porte-sujet",
                    "Une identité attestée porte le sujet stable que son fournisseur lui attribue.");
        }
        identifiant = identifiant.strip().toLowerCase(Locale.ROOT);
        attributs = attributs == null ? AttributsDuLocataire.AUCUN : attributs;
        garantie = garantie == null || garantie.isBlank() || garantie.length() > LONGUEUR_MAXIMALE_DE_LA_GARANTIE
                ? null : garantie.strip();
    }

    public Optional<Instant> instantDAuthentification() {
        return Optional.ofNullable(authentifieeA);
    }
}
