#!/bin/bash

# A sample script to test the Remote Executer
echo "--- Starting test script ---"

# 1. Print system info
echo "Running on hostname: $(hostname)"
echo "Current user: $(whoami)"
echo "Current directory: $(pwd)"

# 2. Simulate some work
echo "Simulating work for 10 seconds..."
for i in {1..10}; do
  echo "Working... $i/10"
  sleep 1
done

# 3. Print final status
echo "--- Test script completed successfully ---"
exit 0
