package org.springframework.samples.petclinic.report;

import org.springframework.samples.petclinic.cases.Argument;
import org.springframework.samples.petclinic.cases.VerificationStatus;

public class CaseReport {

	String premise;

	String predicate;

	private VerificationStatus verificationStatus;

	public String getPredicate() {
		return predicate;
	}

	public String getPremise() {
		return premise;
	}

	public void setPredicate(String predicate) {
		this.predicate = predicate;
	}

	public void setPremise(String premise) {
		this.premise = premise;
	}

	public void setVerificationStatus(VerificationStatus verificationStatus) {
		this.verificationStatus = verificationStatus;
	}

	public VerificationStatus getVerificationStatus() {
		return verificationStatus;
	}

	private Integer argumentId;

	private String warrant;

	private String source;

	public Integer getArgumentId() {
		return argumentId;
	}

	public String getWarrant() {
		return warrant;
	}

	public String getSource() {
		return source;
	}

	/** The details shown when a row of the report is opened. */
	void setDetails(Argument argument) {
		this.argumentId = argument.getId();
		this.warrant = argument.getWarrant();
		this.source = argument.getSource() != null ? argument.getSource().getName() : null;
	}

}
