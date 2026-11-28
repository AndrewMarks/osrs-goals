package com.osrsgoals;

public enum FireworksMode
{
	OFF("Off"),
	MILESTONES("Milestones"),
	ALL("All");

	private final String label;

	FireworksMode(String label)
	{
		this.label = label;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
