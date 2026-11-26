package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Invitation par courriel à ouvrir le portail partenaire (critère 8.6, ADR-0059) : elle dit seulement que du
 * nouveau attend, jamais quoi ni pour qui — un courriel traverse une infrastructure tierce et se lit sur un écran
 * verrouillé (AD-18). Elle retient les avis qu'elle signale, pour qu'un même avis ne déclenche jamais deux
 * invitations.
 */
public record InvitationAuPortail(UUID identifiant, IdentifiantEtablissement etablissement, UUID partenaire,
                                  String destinataire, Set<CleDAvis> avis, Instant emiseLe, boolean remise) {

    /** Le texte entier de l'invitation, le même pour tous : rien de la demande, de l'usager ni du mandat. */
    public static final String MESSAGE = "Du nouveau vous attend sur votre portail partenaire.";

    /** Un avis tel qu'on le reconnaît d'une lecture à l'autre : sa nature, ce qu'il désigne, et quand. */
    public record CleDAvis(NatureDAvis nature, UUID reference, Instant le) {

        public CleDAvis {
            Objects.requireNonNull(nature, "nature");
            Objects.requireNonNull(reference, "reference");
            Objects.requireNonNull(le, "le");
        }

        public static CleDAvis de(FilDesAvis.Avis avis) {
            return new CleDAvis(avis.nature(), avis.reference(), avis.le());
        }
    }

    public InvitationAuPortail {
        if (identifiant == null || etablissement == null || partenaire == null || emiseLe == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.invitation-nomme-son-etablissement-son",
                    "Une invitation nomme son établissement, son partenaire et son instant.");
        }
        if (destinataire == null || destinataire.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.invitation-part-vers-courriel-partenaire",
                    "Une invitation part vers le courriel du partenaire.");
        }
        if (avis == null || avis.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.invitation-signale-moins-avis",
                    "Une invitation signale au moins un avis.");
        }
        avis = Set.copyOf(avis);
    }

    /**
     * Les avis du fil que nulle invitation remise n'a encore signalés; aucun s'il n'y a rien de nouveau. Un avis
     * dont l'invitation n'a pas été remise reste à signaler.
     */
    public static Optional<Set<CleDAvis>> aSignaler(List<FilDesAvis.Avis> fil, Set<CleDAvis> dejaSignales) {
        Set<CleDAvis> nouveaux = new LinkedHashSet<>();
        for (FilDesAvis.Avis un : fil) {
            CleDAvis cle = CleDAvis.de(un);
            if (!dejaSignales.contains(cle)) {
                nouveaux.add(cle);
            }
        }
        return nouveaux.isEmpty() ? Optional.empty() : Optional.of(nouveaux);
    }

    /** La même invitation, une fois le transport tenté, avec ce que la passerelle a rapporté. */
    public InvitationAuPortail avecLeResultat(boolean transportAbouti) {
        return new InvitationAuPortail(identifiant, etablissement, partenaire, destinataire, avis, emiseLe,
                transportAbouti);
    }
}
