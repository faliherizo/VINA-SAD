package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.RegistreDesTentativesSurCompteInconnu;
import ca.vinaitsolution.telesoin.domain.identite.TentativeSurCompteInconnu;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * La lecture du registre des tentatives sur compte inconnu (Devis 18.13, 16.13; US-508, ADR-0130) : ce que la
 * plateforme a consigné sans pouvoir l'imputer à un établissement (US-474, Liquibase 155), rendu lisible à
 * l'exploitation sans passer par la base.
 *
 * <p><strong>Réservée à l'exploitation</strong> (super-administration), refusée à tout autre rôle : le registre est
 * celui de la plateforme, non d'un établissement. <strong>La lecture est journalisée</strong> : qui a consulté une
 * liste de tentatives d'intrusion laisse sa trace, refus compris.
 *
 * <p><strong>Période</strong> en jours civils au fuseau de la plateforme, bornes comprises : les trente derniers jours
 * par défaut, jamais plus de {@value #JOURS_AU_PLUS} jours — le registre n'en garde pas davantage (épuration après
 * treize mois). Les tentatives se lisent page par page, les plus récentes d'abord, chacune avec le nombre de
 * tentatives de la période qui portent la même empreinte.
 */
public class ConsulterLesTentativesSurCompteInconnu {

    static final int JOURS_PAR_DEFAUT = 30;
    static final int JOURS_AU_PLUS = 400;

    private final RegistreDesTentativesSurCompteInconnu registre;
    private final Clock horloge;
    private final ZoneId fuseau;

    public ConsulterLesTentativesSurCompteInconnu(RegistreDesTentativesSurCompteInconnu registre, Clock horloge,
                                                  ZoneId fuseau) {
        this.registre = registre;
        this.horloge = horloge;
        this.fuseau = fuseau;
    }

    /** Une tentative telle que l'écran la montre : jamais l'identifiant saisi, seulement son empreinte. */
    public record VueTentative(String identifiant, Instant survenueA, String empreinte, String voie,
                               long repetitions) {

        static VueTentative de(TentativeSurCompteInconnu tentative) {
            return new VueTentative(tentative.identifiant().toString(), tentative.survenueA(), tentative.empreinte(),
                    tentative.voie(), tentative.repetitions());
        }
    }

    /** Une page du registre pour une période : ses bornes effectives, le fuseau où elles se lisent, et le total. */
    public record VueDesTentatives(LocalDate du, LocalDate au, String fuseau, List<VueTentative> tentatives,
                                   int page, int taille, long total, int pages) {

        public VueDesTentatives {
            tentatives = List.copyOf(tentatives);
        }
    }

    /**
     * @param du premier jour, compris; trente jours avant {@code au} s'il est omis
     * @param au dernier jour, compris; aujourd'hui s'il est omis
     */
    @Journalise(ActeJournalise.CONSULTER_LES_TENTATIVES_SUR_COMPTE_INCONNU)
    public VueDesTentatives pendant(ContexteAutorisation contexte, LocalDate du, LocalDate au,
                                    Pagination pagination) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        LocalDate fin = au == null ? LocalDate.now(horloge.withZone(fuseau)) : au;
        LocalDate debut = du == null ? fin.minusDays(JOURS_PAR_DEFAUT - 1L) : du;
        if (debut.isAfter(fin)) {
            throw new RegleMetierViolee("refus.application.identite.tentatives-periode-inversee",
                    "Le premier jour de la période ne peut pas suivre le dernier.");
        }
        if (ChronoUnit.DAYS.between(debut, fin) >= JOURS_AU_PLUS) {
            throw new RegleMetierViolee("refus.application.identite.tentatives-periode-trop-longue",
                    "La période ne peut pas dépasser 400 jours : le registre n'en garde pas davantage.");
        }
        Page<TentativeSurCompteInconnu> page = registre.pendant(new FenetreTemporelle(
                debut.atStartOfDay(fuseau).toInstant(), fin.plusDays(1).atStartOfDay(fuseau).toInstant()
                .minusNanos(1)), pagination);
        return new VueDesTentatives(debut, fin, fuseau.getId(),
                page.elements().stream().map(VueTentative::de).toList(), page.numeroPage(), page.taillePage(),
                page.total(), page.nombreDePages());
    }
}
