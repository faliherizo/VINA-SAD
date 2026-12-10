package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Ce que le suivi des services rendus confie au fournisseur pour faire signer sur place (ADR-0209) : l'empreinte du
 * récapitulatif — jamais le récapitulatif —, une référence opaque, le signataire déclaré et l'intervenant présent,
 * dont Télésoin atteste l'authentification.
 *
 * @param empreinte SHA-256 hexadécimal du récapitulatif à signer
 * @param langue    code de langue de l'interface du signataire (fr, en)
 */
public record DemandeDeSignatureSurPlace(IdentifiantEtablissement etablissement, String empreinte, String reference,
                                         Signataire signataire, Accompagnant accompagnant, String langue) {

    public DemandeDeSignatureSurPlace {
        Objects.requireNonNull(etablissement, "etablissement");
        Objects.requireNonNull(empreinte, "empreinte");
        Objects.requireNonNull(reference, "reference");
        Objects.requireNonNull(signataire, "signataire");
        Objects.requireNonNull(accompagnant, "accompagnant");
        Objects.requireNonNull(langue, "langue");
    }

    /**
     * Qui signe, tel qu'il est déclaré sur place.
     *
     * @param represente la personne représentée, pour un représentant : l'usager de l'occurrence
     */
    public record Signataire(String nom, QualiteDuSignataire qualite, Optional<String> represente) {

        public Signataire {
            Objects.requireNonNull(nom, "nom");
            Objects.requireNonNull(qualite, "qualite");
            represente = Objects.requireNonNullElse(represente, Optional.<String>empty());
        }
    }

    /**
     * L'intervenant présent : son compte, l'instant de sa dernière preuve d'identité et les méthodes que sa
     * session a réellement franchies ({@code amr}).
     */
    public record Accompagnant(String compte, Instant authentifieLe, Set<String> methodes) {

        public Accompagnant {
            Objects.requireNonNull(compte, "compte");
            Objects.requireNonNull(authentifieLe, "authentifieLe");
            methodes = Set.copyOf(Objects.requireNonNullElse(methodes, Set.of()));
        }
    }
}
