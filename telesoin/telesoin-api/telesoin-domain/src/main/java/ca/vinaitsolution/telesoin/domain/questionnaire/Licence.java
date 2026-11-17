package ca.vinaitsolution.telesoin.domain.questionnaire;

/**
 * Régime de droits d'un questionnaire.
 *
 * <p>Ce n'est pas une étiquette documentaire : c'est ce qui décide si l'établissement peut publier
 * l'instrument. Les échelles cliniques normalisées — celles dont la validité psychométrique est
 * établie et publiée — sont presque toutes sous licence, et leur usage sans droit expose
 * l'établissement autant qu'il fausse la comparabilité si l'on y touche.
 */
public enum Licence {

    /**
     * Instrument rédigé par l'établissement, ou repris d'une base libre de droits.
     *
     * <p>Publiable sans condition. C'est le cas des séries de départ fournies avec la plateforme :
     * elles sont un point de départ ajustable, non des instruments validés, et le tableau de
     * provenance doit le dire plutôt que de laisser croire le contraire.
     */
    LIBRE("Libre de droits ou rédigé sur place"),

    /**
     * Instrument normalisé, dont l'usage suppose un droit acquis auprès de son détenteur.
     *
     * <p>Sa publication exige que le droit d'usage ait été <strong>confirmé et imputé</strong> :
     * qui l'a vérifié, et quand. Sans cela, l'instrument se retrouve en service parce que personne
     * n'a posé la question — et la question ne se pose plus qu'au moment d'un audit.
     */
    SOUS_LICENCE("Sous licence : droit d'usage requis"),

    /**
     * Instrument dont le régime n'a pas encore été établi.
     *
     * <p>Distinct de « libre » à dessein. Ne pas savoir n'est pas la même chose que savoir que
     * c'est libre, et les confondre revient à traiter l'ignorance comme une autorisation.
     */
    A_ETABLIR("Régime de droits à établir");

    private final String libelle;

    Licence(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    /** Le régime exige-t-il un droit d'usage confirmé avant publication ? */
    public boolean exigeUnDroitDUsage() {
        return this == SOUS_LICENCE;
    }
}
