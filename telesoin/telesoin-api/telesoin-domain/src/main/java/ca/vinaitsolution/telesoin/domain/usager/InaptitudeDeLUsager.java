package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * L'inaptitude de l'usager, consignée à sa fiche (US-646, ADR-0263) : le jour où elle a été constatée et sa précision —
 * régime de protection, évaluation, jugement. Tant qu'elle n'est pas levée, l'usager n'est pas invité au portail et son
 * compte, s'il en avait un, est suspendu; son représentant agit pour lui, par son propre compte.
 *
 * <p>Rien ne s'efface : la levée horodate l'inaptitude, qui reste à l'historique de la fiche.
 */
public final class InaptitudeDeLUsager {

    static final int LONGUEUR_DE_LA_PRECISION = 500;

    private final UUID identifiant;
    private final IdentifiantUsager usager;
    private final IdentifiantEtablissement etablissement;
    private final LocalDate constateeLe;
    private final String precision;
    private final GesteDuPersonnel consignation;
    private GesteDuPersonnel levee;

    /** Ce qui a été constaté, et à quelle fiche. */
    public record Constat(IdentifiantUsager usager, IdentifiantEtablissement etablissement, LocalDate constateeLe,
                         String precision) {
    }

    private InaptitudeDeLUsager(UUID identifiant, Constat constat, GesteDuPersonnel consignation,
                                GesteDuPersonnel levee) {
        this.identifiant = Objects.requireNonNull(identifiant, "identifiant");
        this.usager = Objects.requireNonNull(constat.usager(), "usager");
        this.etablissement = Objects.requireNonNull(constat.etablissement(), "etablissement");
        this.constateeLe = constat.constateeLe();
        this.precision = constat.precision();
        this.consignation = Objects.requireNonNull(consignation, "consignation");
        this.levee = levee;
    }

    /**
     * Consigne l'inaptitude constatée ce jour, au plus tard le jour du geste.
     *
     * @throws InaptitudeInvalide si le jour manque ou est à venir, ou si la précision manque ou dépasse 500 caractères
     */
    public static InaptitudeDeLUsager consigner(UUID identifiant, Constat constat, GesteDuPersonnel geste) {
        String precision = constat.precision() == null ? "" : constat.precision().strip();
        if (constat.constateeLe() == null || constat.constateeLe().isAfter(geste.jour()) || precision.isEmpty()
                || precision.length() > LONGUEUR_DE_LA_PRECISION) {
            throw new InaptitudeInvalide();
        }
        return new InaptitudeDeLUsager(identifiant, new Constat(constat.usager(), constat.etablissement(),
                constat.constateeLe(), precision), geste, null);
    }

    /** Reconstitution depuis la persistance — réservée aux adaptateurs d'infrastructure. */
    public static InaptitudeDeLUsager reconstituer(UUID identifiant, Constat constat, GesteDuPersonnel consignation,
                                                   GesteDuPersonnel levee) {
        return new InaptitudeDeLUsager(identifiant, constat, consignation, levee);
    }

    /**
     * Lève l'inaptitude : l'usager redevient invitable, et la suspension de son compte pour ce motif se lève.
     *
     * @throws AucuneInaptitudeEnVigueur si elle est déjà levée
     */
    public void lever(GesteDuPersonnel geste) {
        if (levee != null) {
            throw new AucuneInaptitudeEnVigueur();
        }
        levee = Objects.requireNonNull(geste, "geste");
    }

    public boolean estEnVigueur() {
        return levee == null;
    }

    public UUID identifiant() {
        return identifiant;
    }

    public IdentifiantUsager usager() {
        return usager;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public LocalDate constateeLe() {
        return constateeLe;
    }

    public String precision() {
        return precision;
    }

    public GesteDuPersonnel consignation() {
        return consignation;
    }

    public Optional<GesteDuPersonnel> levee() {
        return Optional.ofNullable(levee);
    }
}
