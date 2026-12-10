package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.plateforme.ChoixDeMoteurIa;
import ca.vinaitsolution.telesoin.domain.plateforme.ChoixDesMoteursIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotAutorisationsIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotChoixDesMoteursIa;
import ca.vinaitsolution.telesoin.domain.plateforme.MoteurDIa;
import ca.vinaitsolution.telesoin.domain.plateforme.MoteurIaInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.RegistreDesAutorisationsIa;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Les moteurs que la plateforme offre pour un système d'IA, et celui que chaque établissement a retenu
 * (Devis 20.3, ADR-0027).
 *
 * <p><strong>Verrou de souveraineté, au démarrage.</strong> Chaque moteur offert est vérifié à la
 * construction : un moteur déclaré traité hors du Canada fait échouer le démarrage
 * ({@code MoteurHorsDuCanada}), au lieu de servir en attendant qu'on s'en aperçoive.
 *
 * <p><strong>Et à chaque usage.</strong> Le moteur sollicité est celui que l'établissement a retenu au
 * jour de son calendrier; à défaut de choix, le premier offert — les règles locales, en service. Un
 * modèle n'est sollicité que sous une autorisation écrite en vigueur au registre de l'établissement.
 *
 * <p>Le moteur se décrit lui-même à chaque lecture ({@link Offert#descripteur()}) : sa signature et sa
 * nature sont celles qu'il déclare, pas une copie faite au démarrage qui pourrait diverger.
 *
 * @param <P> le port du système (assistant, guide, rédacteur clinique…)
 */
public final class MoteursDIa<P> {

    /** Un moteur offert : l'instance qui sert, et ce qu'elle déclare d'elle-même. */
    public record Offert<P>(P instance, Function<? super P, MoteurDIa> description) {

        public Offert {
            if (instance == null || description == null) {
                throw new MoteurIaInvalide("refus.application.plateforme.moteur-offert-porte-instance-description",
                        "Un moteur offert porte son instance et sa description.");
            }
        }

        public MoteurDIa descripteur() {
            return description.apply(instance);
        }
    }

    private final String systeme;
    private final List<Offert<P>> offerts;
    /** Lecture seule : les choix s'inscrivent par {@link ChoisirLeMoteurIa}, jamais par ici. */
    private final Function<IdentifiantEtablissement, ChoixDesMoteursIa> choix;
    private final DepotAutorisationsIa autorisations;
    private final CalendrierDesEtablissements calendrier;

    /**
     * @param offerts le premier sert à défaut de choix : la plateforme y place les règles locales
     * @throws ca.vinaitsolution.telesoin.domain.plateforme.MoteurHorsDuCanada si l'un est traité hors du Canada
     */
    public MoteursDIa(String systeme, List<Offert<P>> offerts, DepotChoixDesMoteursIa choix,
                      DepotAutorisationsIa autorisations, CalendrierDesEtablissements calendrier) {
        this(systeme, offerts, (Function<IdentifiantEtablissement, ChoixDesMoteursIa>) choix::de, autorisations,
                calendrier);
    }

    private MoteursDIa(String systeme, List<Offert<P>> offerts,
                       Function<IdentifiantEtablissement, ChoixDesMoteursIa> choix,
                       DepotAutorisationsIa autorisations, CalendrierDesEtablissements calendrier) {
        if (systeme == null || systeme.isBlank() || offerts == null || offerts.isEmpty()) {
            throw new MoteurIaInvalide("refus.application.plateforme.systeme-ia-nomme-cle-offre-moins-moteur",
                    "Un système d'IA nomme sa clé et offre au moins un moteur.");
        }
        Set<String> cles = new HashSet<>();
        for (Offert<P> offert : offerts) {
            MoteurDIa moteur = offert.descripteur();
            moteur.exigerAuCanada();
            if (!cles.add(moteur.cle())) {
                throw new MoteurIaInvalide("refus.application.plateforme.moteur-offert-deux-fois",
                        "Le moteur « {{cle}} » est offert deux fois pour « {{systeme}} ».",
                        ParametreDeRefus.texte("cle", String.valueOf(moteur.cle())),
                        ParametreDeRefus.texte("systeme", String.valueOf(systeme)));
            }
        }
        this.systeme = systeme;
        this.offerts = List.copyOf(offerts);
        this.choix = choix;
        this.autorisations = autorisations;
        this.calendrier = calendrier;
    }

    /**
     * Un système servi par un seul moteur, sans choix possible : celui que la plateforme déclare.
     *
     * @param autorisations lu seulement si le moteur est un modèle
     */
    public static <P> MoteursDIa<P> unique(String systeme, P instance, Function<? super P, MoteurDIa> description,
                                           DepotAutorisationsIa autorisations, CalendrierDesEtablissements calendrier) {
        return new MoteursDIa<>(systeme, List.of(new Offert<>(instance, description)),
                (Function<IdentifiantEtablissement, ChoixDesMoteursIa>) ChoixDesMoteursIa::aucun, autorisations,
                calendrier);
    }

    public String systeme() {
        return systeme;
    }

    public List<MoteurDIa> offerts() {
        return offerts.stream().map(Offert::descripteur).toList();
    }

    /** Plus d'un moteur offert : l'établissement a un choix à faire. */
    public boolean offreUnChoix() {
        return offerts.size() > 1;
    }

    public Optional<MoteurDIa> offert(String cle) {
        return offerts().stream().filter(moteur -> moteur.cle().equals(cle)).findFirst();
    }

    /** Les choix de l'établissement pour ce système, du plus récent au plus ancien. */
    public List<ChoixDeMoteurIa> historiquePour(IdentifiantEtablissement etablissement) {
        return choix.apply(etablissement).historique(systeme);
    }

    /** Le moteur que l'établissement a retenu au jour de son calendrier, ou celui qui sert à défaut. */
    public MoteurDIa retenuPour(IdentifiantEtablissement etablissement) {
        return retenu(etablissement).descripteur();
    }

    /**
     * Le choix en vigueur nomme un moteur que la plateforme n'offre plus (son secret d'accès a été retiré).
     *
     * <p>Le moteur par défaut sert alors — moins d'IA, jamais plus, sous sa propre signature — et l'écart
     * est dit à l'établissement plutôt que tu.
     */
    public Optional<String> choixNonOffertPour(IdentifiantEtablissement etablissement) {
        return choixEnVigueur(etablissement).map(ChoixDeMoteurIa::moteur)
                .filter(cle -> offert(cle).isEmpty());
    }

    /** Pourquoi le moteur retenu ne peut pas servir aujourd'hui; vide s'il le peut. */
    public Optional<String> empechementPour(IdentifiantEtablissement etablissement) {
        MoteurDIa moteur = retenuPour(etablissement);
        return moteur.empechementLe(registreSiSoumis(moteur, etablissement), aujourdHui(etablissement));
    }

    /**
     * Le moteur à solliciter pour cet établissement, une fois les verrous passés.
     *
     * @param usage ce qui est refusé, dit à la personne qui le demande
     * @throws ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIaRequise si un modèle n'est pas autorisé
     */
    public P exigerPour(IdentifiantEtablissement etablissement, String usage) {
        Offert<P> retenu = retenu(etablissement);
        MoteurDIa moteur = retenu.descripteur();
        moteur.exigerUtilisableLe(registreSiSoumis(moteur, etablissement), aujourdHui(etablissement), usage);
        return retenu.instance();
    }

    /** L'instance retenue, sans verrou : pour dire qui rédigerait, jamais pour le faire rédiger. */
    public P instancePour(IdentifiantEtablissement etablissement) {
        return retenu(etablissement).instance();
    }

    private Offert<P> retenu(IdentifiantEtablissement etablissement) {
        return choixEnVigueur(etablissement)
                .flatMap(ligne -> offerts.stream()
                        .filter(offert -> offert.descripteur().cle().equals(ligne.moteur())).findFirst())
                .orElse(offerts.getFirst());
    }

    private Optional<ChoixDeMoteurIa> choixEnVigueur(IdentifiantEtablissement etablissement) {
        return choix.apply(etablissement).enVigueurLe(systeme, aujourdHui(etablissement));
    }

    /**
     * Le registre n'est lu que pour un modèle : des règles locales servent sans lui, y compris là où aucun
     * registre n'est branché.
     */
    private RegistreDesAutorisationsIa registreSiSoumis(MoteurDIa moteur, IdentifiantEtablissement etablissement) {
        return moteur.estSoumisALAutorisation() ? autorisations.de(etablissement) : null;
    }

    private LocalDate aujourdHui(IdentifiantEtablissement etablissement) {
        return calendrier.aujourdHui(etablissement);
    }
}
