package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Le report d'un consentement du dossier versé au dossier conservé, à la fusion (critère 19.7, US-647, ADR-0028,
 * ADR-0244).
 *
 * <p>Le consentement est donné par la personne, non par la ligne du registre : la fusion dit que les deux dossiers
 * sont la même personne, et l'autorisation qu'elle a donnée à un proche vaut pour son dossier vivant. Mais elle doit
 * rester <strong>révocable par elle</strong> : une session d'usager ouvre désormais le dossier conservé, d'où le
 * consentement du dossier versé ne se gérerait plus. Le consentement d'origine est donc révoqué et un consentement
 * de même bénéficiaire, type et portée est accordé au dossier conservé — sauf si le conservé en porte déjà un actif
 * pour ce bénéficiaire, qui prévaut (le moins étendu des deux ne s'élargit pas en silence).
 *
 * <p>À l'annulation de la fusion, le dossier versé retrouve un consentement pour chaque bénéficiaire que l'usager
 * n'a pas révoqué entre-temps au dossier conservé, et le consentement reporté y est révoqué. Une révocation faite
 * pendant la fusion est respectée : rien ne la défait.
 *
 * @param conserve le dossier conservé où le consentement est reporté
 * @param origine  le consentement du dossier versé, révoqué au report
 * @param reporte  le consentement accordé au dossier conservé; absent si le conservé en portait déjà un
 * @param retabli  le consentement accordé de nouveau au dossier versé à l'annulation; absent sinon
 */
public record ReportDeConsentement(UUID identifiant, IdentifiantEtablissement etablissement, UUID cause,
                                   IdentifiantUsager conserve, UUID origine, Optional<UUID> reporte, Instant reporteLe,
                                   Optional<Instant> retabliLe, Optional<UUID> retabli) {

    public ReportDeConsentement {
        if (identifiant == null || etablissement == null || cause == null || conserve == null || origine == null
                || reporteLe == null) {
            throw new RegleMetierViolee("refus.domaine.consentement.report-nomme-cause-origine-date",
                    "Un report de consentement nomme sa cause, le consentement d'origine et sa date.");
        }
        reporte = reporte == null ? Optional.empty() : reporte;
        retabliLe = retabliLe == null ? Optional.empty() : retabliLe;
        retabli = retabli == null ? Optional.empty() : retabli;
    }

    /** Le consentement du dossier versé doit-il être accordé au conservé, ou celui-ci en porte-t-il déjà un ? */
    public static boolean aAccorderAuConserve(Consentement duVerse, List<Consentement> duConserve,
                                               Instant maintenant) {
        return duConserve.stream().noneMatch(consentement -> actifPour(consentement, duVerse.beneficiaire(),
                maintenant));
    }

    /** Le dossier versé doit-il retrouver ce consentement ? Oui si l'usager n'a pas révoqué ce bénéficiaire. */
    public static boolean aRetablir(Consentement origine, List<Consentement> duConserve, Instant maintenant) {
        return duConserve.stream().anyMatch(consentement -> actifPour(consentement, origine.beneficiaire(),
                maintenant));
    }

    public boolean estRetabli() {
        return retabliLe.isPresent();
    }

    /** Le report clos par l'annulation de la fusion; déjà clos, il reste tel quel. */
    public ReportDeConsentement clore(Instant le, Optional<UUID> accordeDeNouveau) {
        return estRetabli() ? this : new ReportDeConsentement(identifiant, etablissement, cause, conserve, origine,
                reporte, reporteLe, Optional.of(le), accordeDeNouveau);
    }

    private static boolean actifPour(Consentement consentement, String beneficiaire, Instant maintenant) {
        return consentement.estActifA(maintenant) && consentement.beneficiaire().equals(beneficiaire);
    }
}
