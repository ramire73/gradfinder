package ca.gradfinder.fees;

/** Who pays a fee. Domestic means Canadian citizens and permanent residents. */
public enum Residency {
  DOMESTIC("Domestic"),
  INTERNATIONAL("International");

  private final String column;

  Residency(String column) {
    this.column = column;
  }

  /**
   * The part of a ProgramFields key that names the residency, for example "Domestic" in
   * "tuitionPerYearDomestic".
   */
  public String column() {
    return column;
  }
}
