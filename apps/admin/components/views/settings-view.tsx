"use client"

import { mockSettings } from "@/lib/mock-data"
import { Card } from "@/components/ui/card"
import { Building2, Phone, Mail, MapPin, Percent } from "lucide-react"
import { Input } from "@/components/ui/input"
import { Button } from "@/components/ui/button"

export function SettingsView() {
  const settings = mockSettings

  return (
    <div className="p-8 space-y-6">
      {/* Header */}
      <div>
        <h1 className="text-3xl font-bold text-foreground flex items-center gap-3">
          <Building2 className="w-8 h-8 text-primary" />
          System Settings
        </h1>
        <p className="text-foreground/60 mt-2">Manage Afico Enterprise Configuration</p>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Company Information */}
        <Card className="p-6 space-y-4">
          <h3 className="text-lg font-semibold text-foreground">Company Information</h3>
          <div className="space-y-3">
            <div>
              <label className="text-sm text-foreground/60">Company Name</label>
              <Input value={settings.companyName} readOnly className="mt-1" />
            </div>
            <div>
              <label className="text-sm text-foreground/60 flex items-center gap-2">
                <Mail className="w-4 h-4" />
                Email
              </label>
              <Input value={settings.companyEmail} readOnly className="mt-1" />
            </div>
            <div>
              <label className="text-sm text-foreground/60 flex items-center gap-2">
                <Phone className="w-4 h-4" />
                Phone
              </label>
              <Input value={settings.companyPhone} readOnly className="mt-1" />
            </div>
            <div>
              <label className="text-sm text-foreground/60 flex items-center gap-2">
                <MapPin className="w-4 h-4" />
                Address
              </label>
              <Input value={settings.address} readOnly className="mt-1" />
            </div>
          </div>
        </Card>

        {/* Loan Settings */}
        <Card className="p-6 space-y-4">
          <h3 className="text-lg font-semibold text-foreground">Loan Configuration</h3>
          <div className="space-y-3">
            <div>
              <label className="text-sm text-foreground/60 flex items-center gap-2">
                <Percent className="w-4 h-4" />
                Daily Interest Rate
              </label>
              <Input value={`${(settings.dailyInterestRate * 100).toFixed(2)}%`} readOnly className="mt-1" />
            </div>
            <div>
              <label className="text-sm text-foreground/60">Processing Fee</label>
              <Input value={`$${settings.loanProcessingFee}`} readOnly className="mt-1" />
            </div>
            <div>
              <label className="text-sm text-foreground/60">Min Loan Amount</label>
              <Input value={`$${settings.minLoanAmount.toLocaleString()}`} readOnly className="mt-1" />
            </div>
            <div>
              <label className="text-sm text-foreground/60">Max Loan Amount</label>
              <Input value={`$${settings.maxLoanAmount.toLocaleString()}`} readOnly className="mt-1" />
            </div>
            <div>
              <label className="text-sm text-foreground/60">Default Loan Term</label>
              <Input value={`${settings.defaultLoanTerm} days`} readOnly className="mt-1" />
            </div>
          </div>
        </Card>

        {/* System Settings */}
        <Card className="p-6 space-y-4 lg:col-span-2">
          <h3 className="text-lg font-semibold text-foreground">System Settings</h3>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div>
              <label className="text-sm text-foreground/60">Currency Symbol</label>
              <Input value={settings.currencySymbol} readOnly className="mt-1" />
            </div>
            <div>
              <label className="text-sm text-foreground/60">Time Zone</label>
              <Input value={settings.timeZone} readOnly className="mt-1" />
            </div>
          </div>
        </Card>

        {/* Action Buttons */}
        <div className="lg:col-span-2 flex gap-3">
          <Button className="bg-primary hover:bg-primary/90">Save Changes</Button>
          <Button variant="outline">Reset</Button>
        </div>
      </div>
    </div>
  )
}
