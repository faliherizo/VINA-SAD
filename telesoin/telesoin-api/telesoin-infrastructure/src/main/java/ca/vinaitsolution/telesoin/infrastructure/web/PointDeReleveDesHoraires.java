package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires;
import ca.vinaitsolution.telesoin.application.planification.ReleverLesHoraires;
import ca.vinaitsolution.telesoin.application.planification.ReleverLesHoraires.DemandeDeReleve;
import ca.vinaitsolution.telesoin.domain.clientexterne.ScopeDEchange;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.planification.AutorisationDeReleve;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import ca.vinaitsolution.telesoin.infrastructure.securite.externe.AuthentificationDuClientExterne;
import ca.vinaitsolution.telesoin.infrastructure.securite.externe.ConversionDuJetonExterne;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Le relevé des horaires servi aux systèmes de l'organisme (critère 17.6; ADR-0230), derrière la façade versionnée de
 * l'API externe : JSON, CSV et schéma publié du format.
 *
 * <p>L'autorisation n'est pas un rôle : c'est le scope {@code telesoin.horaires.relever} que l'établissement a accordé
 * au client authentifié. Sans lui — personne connectée par session, client sans ce scope — le relevé est refusé, même
 * si la chaîne de sécurité de l'API externe l'avait laissé passer.
 */
@Component
public class PointDeReleveDesHoraires {

    static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);
    static final MediaType SCHEMA_JSON = MediaType.parseMediaType("application/schema+json");
    static final String SCHEMA = "/releve/horaires-v1.schema.json";

    private final ReleverLesHoraires relever;
    private final FournisseurContexte fournisseurContexte;
    private final String schema;

    /** Le schéma se lit au démarrage : absent de l'archive, l'application refuse de démarrer plutôt que de servir 500. */
    public PointDeReleveDesHoraires(ReleverLesHoraires relever, FournisseurContexte fournisseurContexte)
            throws IOException {
        this.relever = relever;
        this.fournisseurContexte = fournisseurContexte;
        try (InputStream flux = PointDeReleveDesHoraires.class.getResourceAsStream(SCHEMA)) {
            this.schema = new String(Objects.requireNonNull(flux, SCHEMA).readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    public ReleveDesHoraires json(DemandeDeReleve demande) {
        ContexteAutorisation contexte = fournisseurContexte.courant();
        return relever.relever(contexte, autorisation(contexte), demande);
    }

    /** La même page, en CSV; ses en-têtes disent la page, le nombre de pages et le total. */
    public ResponseEntity<String> csv(DemandeDeReleve demande) {
        ReleveDesHoraires releve = json(demande);
        return ResponseEntity.ok().contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"horaires-" + releve.etablissement()
                        + "-" + releve.fenetre().du() + "-" + releve.fenetre().au() + "-p" + releve.page().numero()
                        + ".csv\"")
                .header("X-Releve-Page", String.valueOf(releve.page().numero()))
                .header("X-Releve-Pages", String.valueOf(releve.page().pages()))
                .header("X-Releve-Total", String.valueOf(releve.page().total()))
                .body(CsvDuReleve.ecrire(releve));
    }

    /** Le schéma JSON du format, tel que publié; il ne dit rien des données et n'exige que le scope. */
    public ResponseEntity<String> schema() {
        autorisation(fournisseurContexte.courant());
        return ResponseEntity.ok().contentType(SCHEMA_JSON).body(schema);
    }

    private static AutorisationDeReleve autorisation(ContexteAutorisation contexte) {
        Authentication authentification = SecurityContextHolder.getContext().getAuthentication();
        String exigee = ConversionDuJetonExterne.autorite(ScopeDEchange.HORAIRES_RELEVER);
        if (authentification instanceof AuthentificationDuClientExterne client
                && client.getAuthorities().stream().anyMatch(autorite -> exigee.equals(autorite.getAuthority()))) {
            return new AutorisationDeReleve(contexte.etablissement(), client.client());
        }
        throw new AccesRefuse("refus.infrastructure.web.releve-exige-scope",
                "Le relevé des horaires exige le scope telesoin.horaires.relever, accordé par l'établissement à ce "
                + "client de l'API externe.");
    }
}
