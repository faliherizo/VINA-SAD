package ca.vinaitsolution.telesoin.application.horaire;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.horaire.ExceptionDHoraire;
import ca.vinaitsolution.telesoin.domain.horaire.HoraireType;
import ca.vinaitsolution.telesoin.domain.horaire.Pause;
import ca.vinaitsolution.telesoin.domain.horaire.PlageDuJour;
import ca.vinaitsolution.telesoin.domain.horaire.Quart;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Horaire type et exceptions ponctuelles d'un intervenant (critère 5.1 du Devis, ADR-0033), gérés par
 * qui en a la permission, dans la portée de ses équipes.
 *
 * <p>Changer l'horaire, c'est inscrire une version datée d'aujourd'hui ou plus tard : la version en
 * vigueur continue de valoir jusqu'à la veille, et rien de ce qui a été prévu sur elle n'est réécrit. Les
 * secteurs desservis sont des territoires actifs de l'établissement (ADR-0024).
 */
public class GererLesHoraires {

    private final AccesAuxHoraires acces;

    public GererLesHoraires(SourcesDesHoraires sources) {
        this.acces = new AccesAuxHoraires(sources);
    }

    public record CommandePause(LocalTime debut, LocalTime fin) {
    }

    public record CommandeQuart(DayOfWeek jour, LocalTime debut, LocalTime fin, List<CommandePause> pauses) {
    }

    public record CommandeHoraire(LocalDate dateEffet, List<CommandeQuart> quarts, List<String> secteurs) {
    }

    /** Une plage d'exception; une pause s'y exprime en deux plages, de part et d'autre. */
    public record CommandePlage(LocalTime debut, LocalTime fin) {
    }

    public record CommandeException(LocalDate date, List<CommandePlage> plages, String motif) {
    }

    /** Inscrit une nouvelle version de l'horaire type, à compter de sa date d'effet. */
    @Journalise(ActeJournalise.FIXER_UN_HORAIRE)
    public VuesDesHoraires.VueVersion fixerLHoraire(ContexteAutorisation contexte, String intervenant,
                                                    CommandeHoraire commande) {
        acces.exigerLaGestionDe(contexte, intervenant);
        if (commande == null) {
            throw new RegleMetierViolee("refus.application.horaire.indiquez-date-effet-quarts-horaire",
                    "Indiquez la date d'effet et les quarts de l'horaire.");
        }
        List<Territoire> secteurs = Optional.ofNullable(commande.secteurs()).orElse(List.of()).stream()
                .map(code -> territoireActif(contexte, code)).toList();
        List<HoraireType> versions = acces.sources().horaires().versionsDe(contexte, intervenant.strip());
        int numero = versions.stream().mapToInt(HoraireType::version).max().orElse(0) + 1;
        HoraireType horaire = HoraireType.etablir(acces.nouvelIdentifiant(), contexte.etablissement(), intervenant,
                numero, commande.dateEffet(), quarts(commande.quarts()), secteurs.stream().map(Territoire::code).toList(),
                acces.acte(contexte));
        acces.sources().horaires().ajouter(horaire);
        LocalDate aujourdHui = acces.aujourdHui(contexte);
        List<HoraireType> toutes = new ArrayList<>(versions);
        toutes.add(horaire);
        return ConsulterLesHoraires.vueVersion(horaire, HoraireType.enVigueurLe(toutes, aujourdHui), aujourdHui,
                secteurs);
    }

    /** Prévoit une exception pour un jour : d'autres heures, ou aucune. */
    @Journalise(ActeJournalise.PREVOIR_UNE_EXCEPTION_D_HORAIRE)
    public VuesDesHoraires.VueException prevoirUneException(ContexteAutorisation contexte, String intervenant,
                                                            CommandeException commande) {
        acces.exigerLaGestionDe(contexte, intervenant);
        if (commande == null) {
            throw new RegleMetierViolee("refus.application.horaire.indiquez-jour-heures-motif-exception",
                    "Indiquez le jour, les heures et le motif de l'exception.");
        }
        ExceptionDHoraire exception = ExceptionDHoraire.prevoir(acces.nouvelIdentifiant(), contexte.etablissement(),
                intervenant, commande.date(), plages(commande.plages()), commande.motif(), acces.acte(contexte));
        boolean dejaPrevue = acces.sources().exceptions()
                .entre(contexte, List.of(exception.intervenant()), exception.date(), exception.date()).stream()
                .anyMatch(ExceptionDHoraire::estActive);
        if (dejaPrevue) {
            throw new RegleMetierViolee("refus.application.horaire.exception-deja-prevue-annulez-avant-prevoir-autre",
                    "Une exception est déjà prévue le {{exception}} : annulez-la avant d'en prévoir une autre.",
                    ParametreDeRefus.texte("exception", String.valueOf(exception.date())));
        }
        acces.sources().exceptions().enregistrer(exception);
        return ConsulterLesHoraires.vueException(exception);
    }

    /** Annule une exception, avec son motif; elle reste lisible. */
    @Journalise(ActeJournalise.ANNULER_UNE_EXCEPTION_D_HORAIRE)
    public VuesDesHoraires.VueException annulerUneException(ContexteAutorisation contexte, String identifiant,
                                                            String motif) {
        AccesAuxHoraires.exigerLaGestion(contexte);
        ExceptionDHoraire exception = acces.sources().exceptions()
                .exception(contexte, AccesAuxHoraires.cle(identifiant, "Exception d'horaire"))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.horaire.exception-horaire-introuvable",
                        "Exception d'horaire introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        acces.exigerLaGestionDe(contexte, exception.intervenant());
        ExceptionDHoraire annulee = exception.annuler(new Annulation(contexte.identifiantUtilisateur(),
                acces.horloge(contexte).instant(), motif));
        acces.sources().exceptions().enregistrer(annulee);
        return ConsulterLesHoraires.vueException(annulee);
    }

    private Territoire territoireActif(ContexteAutorisation contexte, String code) {
        Territoire territoire = acces.sources().organisation()
                .territoire(contexte, code == null ? "" : code.strip().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new RegleMetierViolee("refus.application.horaire.secteur-territoire-etablissement",
                        "Le secteur « {{code}} » n'est pas un territoire de l'établissement.",
                        ParametreDeRefus.texte("code", String.valueOf(code))));
        if (!territoire.actif()) {
            throw new RegleMetierViolee("refus.application.horaire.territoire-desactive-dessert-plus",
                    "Le territoire « {{territoire}} » est désactivé : il ne se dessert plus.",
                    ParametreDeRefus.texte("territoire", String.valueOf(territoire.libelle())));
        }
        return territoire;
    }

    private static List<Quart> quarts(List<CommandeQuart> commandes) {
        return Optional.ofNullable(commandes).orElse(List.of()).stream()
                .map(quart -> new Quart(quart.jour(), new PlageDuJour(quart.debut(), quart.fin(), pauses(quart.pauses()))))
                .toList();
    }

    private static List<PlageDuJour> plages(List<CommandePlage> commandes) {
        return Optional.ofNullable(commandes).orElse(List.of()).stream()
                .map(plage -> new PlageDuJour(plage.debut(), plage.fin())).toList();
    }

    private static List<Pause> pauses(List<CommandePause> commandes) {
        return Optional.ofNullable(commandes).orElse(List.of()).stream()
                .map(pause -> new Pause(pause.debut(), pause.fin())).toList();
    }
}
