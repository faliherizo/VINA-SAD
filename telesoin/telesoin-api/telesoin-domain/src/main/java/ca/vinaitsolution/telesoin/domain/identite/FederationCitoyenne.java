package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.net.URI;
import java.time.Instant;
import java.util.List;

/**
 * Le fournisseur d'identité <strong>citoyenne</strong> d'un établissement — en cible le Service québécois d'identité
 * numérique (SQIN), simulé en démonstration — pour ses usagers et leurs proches (US-649, ADR-0264; devis 18.1, 18.2,
 * 18.4, 18.12).
 *
 * <p>Un public, une configuration : celle-ci ne se confond jamais avec celle du personnel
 * ({@link ConfigurationDeFederation}), et ses liaisons ne vivent pas avec les liaisons institutionnelles. Une identité
 * citoyenne n'ouvre donc jamais un compte du personnel, ni l'inverse, quelle que soit la configuration saisie.
 *
 * <p>Ce que l'OpenID Connect du fournisseur exige est porté par {@link #fournisseur()}, avec les mêmes invariants que
 * pour le personnel (HTTPS, référence de secret, portée {@code openid} seule sauf approbation). Ce qui est propre au
 * public citoyen est figé ici : le sujet ({@code sub}) est la seule revendication d'identification, jamais rapprochée
 * d'un compte à la volée — la liaison s'établit à l'activation; ni locataire ni groupes; et le niveau de garantie
 * attesté ({@code acr}), comparé à l'{@linkplain #echelle() échelle} déclarée, tient lieu du second facteur quand il
 * atteint le {@linkplain #garantieMinimale() minimum}.
 */
public record FederationCitoyenne(ConfigurationDeFederation fournisseur, EchelleDeGarantie echelle,
                                  String garantieMinimale) {

    /** Le sujet seul identifie : aucune revendication nominative n'est lue (18.2). */
    public static final String REVENDICATION_D_IDENTIFIANT = "sub";

    public FederationCitoyenne {
        if (fournisseur == null || echelle == null) {
            throw new RegleMetierViolee("refus.domaine.identite.federation-citoyenne-incomplete",
                    "Une fédération citoyenne nomme son fournisseur et son échelle de garantie.");
        }
        if (!REVENDICATION_D_IDENTIFIANT.equals(fournisseur.revendicationDIdentifiant())
                || fournisseur.mfaExigeeDuFournisseur() || fournisseur.locataire() != null
                || fournisseur.lireLesGroupes()) {
            throw new RegleMetierViolee("refus.domaine.identite.federation-citoyenne-sujet-seul",
                    "Une fédération citoyenne identifie par le sujet seul, sans locataire ni groupes : le niveau de "
                    + "garantie y tient lieu de l'authentification multifacteur.");
        }
        garantieMinimale = garantieMinimale == null ? null : garantieMinimale.strip();
        if (!echelle.nomme(garantieMinimale)) {
            throw new RegleMetierViolee("refus.domaine.identite.garantie-minimale-hors-echelle",
                    "Le niveau de garantie minimal est l'un des niveaux de l'échelle déclarée.");
        }
    }

    /** Ce que l'exploitation déclare. */
    public record Declaration(IdentifiantEtablissement etablissement, String libelle, URI emetteur,
                              String identifiantClient, ReferenceDeSecret secret, List<String> portees,
                              String approbationDesAttributs, boolean active) {
    }

    /** Déclare le fournisseur citoyen d'un établissement, avec son échelle et son minimum; signé de son auteur. */
    public static FederationCitoyenne declarer(Declaration declaration, EchelleDeGarantie echelle,
                                               String garantieMinimale, String par, Instant le) {
        return new FederationCitoyenne(new ConfigurationDeFederation(declaration.etablissement(),
                declaration.libelle(), declaration.emetteur(), declaration.identifiantClient(), declaration.secret(),
                REVENDICATION_D_IDENTIFIANT, declaration.portees(), declaration.approbationDesAttributs(), false,
                declaration.active(), par, le), echelle, garantieMinimale);
    }

    public IdentifiantEtablissement etablissement() {
        return fournisseur.etablissement();
    }

    public boolean active() {
        return fournisseur.active();
    }

    /** Le niveau attesté par ce jeton atteint-il le minimum de l'établissement ? Faux s'il n'en atteste aucun. */
    public boolean garantieSuffisante(IdentiteAttestee identite) {
        return echelle.atteint(identite.garantie(), garantieMinimale);
    }
}
