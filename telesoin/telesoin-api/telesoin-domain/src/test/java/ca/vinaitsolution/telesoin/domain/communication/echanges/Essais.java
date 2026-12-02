package ca.vinaitsolution.telesoin.domain.communication.echanges;

import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/** Ce que partagent les essais des échanges : un établissement, des instants et des identifiants fixes. */
final class Essais {

    static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-GIM");
    static final Instant T0 = Instant.parse("2027-03-10T14:00:00Z");
    static final IdentifiantEquipe EQUIPE = new IdentifiantEquipe(new UUID(581, 99));

    private Essais() {
    }

    static Instant apres(long secondes) {
        return T0.plusSeconds(secondes);
    }

    /** Des identifiants qui se suivent : le domaine n'en tire aucun lui-même. */
    static Supplier<UUID> identifiants() {
        AtomicLong suivant = new AtomicLong(1);
        return () -> new UUID(581, suivant.getAndIncrement());
    }

    static Fil.Creation creation(String par) {
        return new Fil.Creation(ICI, par, T0, identifiants());
    }

    /** Un comité dont « inf.gagnon » est modératrice et « inf.roy » membre depuis T0 + 10 s. */
    static Fil comite() {
        Fil fil = Fil.transverse(creation("inf.gagnon"), "Comité des plaies");
        fil.inviter(new Fil.Invitation("inf.roy", RoleDansLeFil.MEMBRE, Optional.empty(), "inf.gagnon"),
                new UUID(581, 50), apres(10));
        return fil;
    }

    static MessageDEchange.Identite identite(UUID id, Fil fil, String auteur, Instant le) {
        return new MessageDEchange.Identite(id, fil.identifiant(), ICI, auteur, le);
    }

    static MessageDEchange message(Fil fil, String auteur, String texte, Instant le) {
        return MessageDEchange.envoyer(identite(UUID.randomUUID(), fil, auteur, le), fil,
                new MessageDEchange.Contenu(texte, Adresse.PUBLIQUE, List.of()), List.of());
    }

    static PieceDEchange piece() {
        return new PieceDEchange(UUID.randomUUID(), "compte-rendu.pdf", FormatDePiece.PDF, 1200, "empreinte",
                EtatDAnalyse.SAIN);
    }
}
